"""Test pack tools with explicitly synthetic, temporary fixtures, never travel data."""
from __future__ import annotations

import datetime as dt
import json
from pathlib import Path
import sqlite3
import subprocess
import sys
import tempfile
import unittest
from unittest.mock import patch

ROOT = Path(__file__).resolve().parents[1]
SCRIPTS = ROOT / 'data' / 'scripts'
sys.path.insert(0, str(SCRIPTS))
import build_pack  # noqa: E402
import import_osm  # noqa: E402
import import_wikivoyage  # noqa: E402
import pack_common  # noqa: E402
import verify_pack  # noqa: E402


def synthetic_place(number: int) -> dict[str, object]:
    return {'name': f'Fixture place {number}', 'name_hi': 'परीक्षण', 'category': 'amenity=test',
            'lat': 0.0, 'lon': 0.0, 'district': 'Shimla',
            'source': f'https://www.openstreetmap.org/node/{number}', 'updated_at': '2020-01-01'}


def make_inputs(root: Path, count: int = 50) -> tuple[Path, Path, Path]:
    # These are deliberately fake fixtures in a temporary folder, not a region pack.
    today = pack_common.utc_today().isoformat()
    places = [synthetic_place(n) for n in range(1, count + 1)]
    checked = [{'source': row['source'], 'checked_on': today} for row in places]
    notes = [{'topic': topic, 'text': 'Synthetic fixture only, not safety advice.', 'reviewed_on': today}
             for topic in sorted(build_pack.REQUIRED_TOPICS)]
    paths = [root / 'places.jsonl', root / 'checked.jsonl', root / 'notes.jsonl']
    for path, rows in zip(paths, (places, checked, notes)):
        path.write_text(''.join(json.dumps(row, ensure_ascii=False) + '\n' for row in rows), encoding='utf-8')
    return tuple(paths)


def build_cli(root: Path, inputs: tuple[Path, Path, Path], output: Path) -> subprocess.CompletedProcess[str]:
    return subprocess.run([sys.executable, str(SCRIPTS / 'build_pack.py'), '--area', 'Shimla',
                           '--version', 'test-only', '--places', str(inputs[0]), '--checked', str(inputs[1]),
                           '--notes', str(inputs[2]), '--output', str(output)],
                          text=True, capture_output=True, check=False)


class PackDataTest(unittest.TestCase):
    def test_osm_import_requires_real_fields(self) -> None:
        node = {'type': 'node', 'id': 42, 'tags': {'name': 'Fixture', 'name:hi': 'परीक्षण', 'amenity': 'test'},
                'lat': 0, 'lon': 0, 'timestamp': '2020-02-03T12:00:00Z'}
        row = import_osm.convert_element(node, 'Shimla')
        self.assertEqual(row['source'], 'https://www.openstreetmap.org/node/42')
        self.assertEqual(row['updated_at'], '2020-02-03')
        self.assertEqual(row['name_hi'], 'परीक्षण')
        for field in ('lat', 'timestamp', 'tags'):
            with self.subTest(field=field), self.assertRaises(ValueError):
                import_osm.convert_element({k: v for k, v in node.items() if k != field}, 'Shimla')
        with self.assertRaises(ValueError):
            import_osm.convert_element({**node, 'lat': float('nan')}, 'Shimla')
        with self.assertRaises(ValueError):
            import_osm.convert_element({**node, 'timestamp': '2020-02-03abc'}, 'Shimla')
        with self.assertRaises(ValueError):
            import_osm.convert_element({**node, 'timestamp': '2020-02-03T12:00:00'}, 'Shimla')

    def test_osm_cli_does_not_overwrite(self) -> None:
        with tempfile.TemporaryDirectory() as folder:
            root = Path(folder)
            source = root / 'input.json'
            source.write_text(json.dumps({'elements': [
                {'type': 'node', 'id': 1, 'tags': {'name': 'Fixture', 'amenity': 'test'},
                 'lat': 0, 'lon': 0, 'timestamp': '2020-01-01T00:00:00Z'},
                {'type': 'node', 'id': 2},
            ]}))
            output = root / 'places.jsonl'
            command = [sys.executable, str(SCRIPTS / 'import_osm.py'), '--input', str(source),
                       '--area', 'Shimla', '--output', str(output)]
            first = subprocess.run(command, capture_output=True, text=True, check=False)
            self.assertEqual(first.returncode, 0, first.stderr)
            self.assertIn('Imported 1 records; skipped 1', first.stdout)
            before = output.read_bytes()
            second = subprocess.run(command, capture_output=True, text=True, check=False)
            self.assertNotEqual(second.returncode, 0)
            self.assertEqual(output.read_bytes(), before)

    def test_article_excerpt_must_be_verbatim(self) -> None:
        document = {'query': {'pages': [{'fullurl': 'https://en.wikivoyage.org/wiki/Fixture',
                                        'lastrevid': 123, 'extract': 'Synthetic article text only.'}]}}
        osm = 'https://www.openstreetmap.org/node/42'
        row = import_wikivoyage.extract_record(document, 'article text', osm, 'wikivoyage')
        self.assertEqual(row['excerpt'], 'article text')
        with self.assertRaises(ValueError):
            import_wikivoyage.extract_record(document, 'made up text', osm, 'wikivoyage')
        with self.assertRaises(ValueError):
            import_wikivoyage.extract_record(document, 'article text', osm, 'wikipedia')
        places = build_pack.validate_places([synthetic_place(42)], 'Shimla')
        with self.assertRaises(ValueError):
            build_pack.apply_narratives(places, [{**row, 'excerpt': 'not in source'}])
        document['query']['pages'][0]['fullurl'] = 'https://en.wikivoyage.org.evil.example/wiki/Fixture'
        with self.assertRaises(ValueError):
            import_wikivoyage.extract_record(document, 'article text', osm, 'wikivoyage')

    def test_reviewed_narrative_is_attributed_in_pack(self) -> None:
        with tempfile.TemporaryDirectory() as folder:
            root = Path(folder)
            inputs = make_inputs(root)
            article = {'query': {'pages': [{'fullurl': 'https://en.wikipedia.org/wiki/Fixture',
                                            'lastrevid': 123, 'extract': 'Synthetic article text only.'}]}}
            source = 'https://www.openstreetmap.org/node/1'
            narrative = import_wikivoyage.extract_record(article, 'article text', source, 'wikipedia')
            path = root / 'narrative.jsonl'
            path.write_text(json.dumps(narrative) + '\n')
            output = root / 'fixture.sqlite'
            command = [sys.executable, str(SCRIPTS / 'build_pack.py'), '--area', 'Shimla', '--version', 'test',
                       '--places', str(inputs[0]), '--checked', str(inputs[1]), '--notes', str(inputs[2]),
                       '--narratives', str(path), '--output', str(output)]
            run = subprocess.run(command, text=True, capture_output=True, check=False)
            self.assertEqual(run.returncode, 0, run.stderr)
            self.assertEqual(verify_pack.verify(output), (50, 50, 4))
            with sqlite3.connect(output) as connection:
                summary, sources = connection.execute("SELECT summary, source FROM place WHERE name = 'Fixture place 1'").fetchone()
            self.assertEqual(summary, 'article text')
            self.assertEqual(json.loads(sources)[1]['revision_id'], 123)
            self.assertEqual(json.loads(sources)[1]['history_url'], 'https://en.wikipedia.org/wiki/Fixture?action=history')

    def test_calendar_month_cutoff(self) -> None:
        self.assertEqual(pack_common.six_months_before(dt.date(2025, 8, 31)), dt.date(2025, 2, 28))
        self.assertEqual(pack_common.six_months_before(dt.date(2024, 8, 31)), dt.date(2024, 2, 29))
        with patch.object(build_pack, 'utc_today', return_value=dt.date(2025, 8, 31)):
            notes = [{'topic': topic, 'text': 'fixture', 'reviewed_on': '2025-02-28'}
                     for topic in build_pack.REQUIRED_TOPICS]
            self.assertEqual(len(build_pack.validate_notes(notes)), 4)
            notes[0]['reviewed_on'] = '2025-02-27'
            with self.assertRaises(ValueError):
                build_pack.validate_notes(notes)

    def test_build_verify_fts_and_no_overwrite(self) -> None:
        with tempfile.TemporaryDirectory() as folder:
            root = Path(folder)
            inputs = make_inputs(root)
            output = root / 'fixture.sqlite'
            run = build_cli(root, inputs, output)
            self.assertEqual(run.returncode, 0, run.stderr)
            self.assertEqual(verify_pack.verify(output), (50, 50, 4))
            with sqlite3.connect(output) as connection:
                self.assertEqual(connection.execute("SELECT count(*) FROM place_fts WHERE place_fts MATCH 'परीक्षण'").fetchone()[0], 50)
                self.assertEqual(connection.execute('SELECT count(*) FROM live_cache').fetchone()[0], 0)
                self.assertEqual(connection.execute('SELECT count(*) FROM place WHERE altitude_m IS NOT NULL').fetchone()[0], 0)
            before = output.read_bytes()
            again = build_cli(root, inputs, output)
            self.assertNotEqual(again.returncode, 0)
            self.assertEqual(before, output.read_bytes())
            second = root / 'second.sqlite'
            self.assertEqual(build_cli(root, inputs, second).returncode, 0)
            self.assertEqual(before, second.read_bytes())

    def test_49_reviews_and_stale_safety_cannot_build(self) -> None:
        with tempfile.TemporaryDirectory() as folder:
            root = Path(folder)
            inputs = make_inputs(root, 49)
            output = root / 'fixture.sqlite'
            run = build_cli(root, inputs, output)
            self.assertNotEqual(run.returncode, 0)
            self.assertIn('at least 50', run.stderr)
            self.assertFalse(output.exists())
            inputs = make_inputs(root, 50)
            notes = [json.loads(line) for line in inputs[2].read_text().splitlines()]
            notes[0]['reviewed_on'] = '2000-01-01'
            inputs[2].write_text(''.join(json.dumps(note) + '\n' for note in notes))
            run = build_cli(root, inputs, output)
            self.assertNotEqual(run.returncode, 0)
            self.assertIn('six calendar months', run.stderr)
            self.assertFalse(output.exists())

    def test_damaged_fts_index_is_detected(self) -> None:
        with tempfile.TemporaryDirectory() as folder:
            root = Path(folder)
            inputs = make_inputs(root)
            output = root / 'fixture.sqlite'
            self.assertEqual(build_cli(root, inputs, output).returncode, 0)
            with sqlite3.connect(output) as connection:
                connection.execute("INSERT INTO place_fts(place_fts) VALUES('delete-all')")
            with self.assertRaises(sqlite3.DatabaseError):
                verify_pack.verify(output)


if __name__ == '__main__':
    unittest.main()
