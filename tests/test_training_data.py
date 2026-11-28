"""Test training tools using fake temporary databases and simulated reviews only."""
from __future__ import annotations

from collections import Counter
import csv
import json
from pathlib import Path
import shutil
import sqlite3
import subprocess
import sys
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / 'data' / 'scripts'))
sys.path.insert(0, str(ROOT / 'training'))
import build_pack  # noqa: E402
import clean_data  # noqa: E402
import data_sources  # noqa: E402
import example_builder  # noqa: E402
import pack_common  # noqa: E402
import review_queue  # noqa: E402


def make_pack(path: Path, area: str) -> None:
    # Entirely synthetic fixtures: never real places, coordinates, or safety advice.
    rows = [{'name': f'Fixture {index}', 'name_hi': '', 'category': 'amenity=test',
             'lat': 0.0, 'lon': 0.0, 'district': area,
             'source': f'https://www.openstreetmap.org/node/{index}', 'updated_at': '2020-01-01'}
            for index in range(1, 51)]
    places = build_pack.validate_places(rows, area)
    today = pack_common.utc_today().isoformat()
    checks = {row['source']: today for row in rows}
    notes = [(topic, 'Synthetic fixture only. Not safety advice.', today) for topic in sorted(build_pack.REQUIRED_TOPICS)]
    build_pack.build(path, area, 'synthetic-test', places, checks, notes)


class TrainingDataTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls) -> None:
        cls.temp = tempfile.TemporaryDirectory()
        root = Path(cls.temp.name)
        cls.packs = []
        for index, area in enumerate(('Kullu-Manali', 'Shimla', 'Rishikesh')):
            path = root / f'fixture-{index}.sqlite'
            make_pack(path, area)
            cls.packs.append(path)
        cls.out = root / 'drafts'
        command = [sys.executable, str(ROOT / 'training/generate_data.py')]
        for path in cls.packs:
            command += ['--pack', str(path)]
        command += ['--out-dir', str(cls.out)]
        run = subprocess.run(command, capture_output=True, text=True, check=False)
        if run.returncode != 0:
            raise AssertionError(run.stderr)
        cls.generator_output = run.stdout
        cls.items = pack_common.read_jsonl(cls.out / 'draft.jsonl')

    @classmethod
    def tearDownClass(cls) -> None:
        cls.temp.cleanup()

    def test_exact_shares_languages_dedup_and_review_sample(self) -> None:
        self.assertIn('2000 drafts and 720 mandatory reviews', self.generator_output)
        self.assertEqual(Counter(item['category'] for item in self.items),
                         {'grounded': 700, 'unknown': 600, 'safety': 400, 'tool': 300})
        for category in ('grounded', 'unknown', 'safety', 'tool'):
            counts = Counter(item['language'] for item in self.items if item['category'] == category)
            self.assertGreaterEqual((counts['hi'] + counts['hinglish']) / sum(counts.values()), 0.30)
        self.assertEqual(len({example_builder.identity(item['messages']) for item in self.items}), 2000)
        self.assertTrue(all(item['review_required'] for item in self.items if item['category'] == 'safety'))
        self.assertEqual(sum(item['review_required'] for item in self.items if item['category'] != 'safety'), 320)
        for item in self.items:
            if item['category'] == 'tool':
                call = json.loads(item['messages'][2]['content'])
                self.assertIn(call['name'], ('get_weather', 'nearby_places', 'get_safety_note'))
                self.assertIsInstance(call['arguments'], dict)

    def test_generation_is_deterministic(self) -> None:
        rebuilt = example_builder.build_drafts(data_sources.load_packs(list(reversed(self.packs))))
        self.assertEqual(self.items, rebuilt)

    def test_live_facts_and_missing_retrieval_are_refused(self) -> None:
        for item in self.items:
            answer = item['messages'][2]['content'].lower()
            if item['category'] == 'unknown' and item['topic'] != 'missing':
                self.assertTrue('online' in answer or 'ऑनलाइन' in answer)
            if item['category'] == 'unknown' and item['topic'] == 'missing':
                self.assertIn('insufficient', item['messages'][0]['content'])
                self.assertTrue('know' in answer or 'पता' in answer or 'pata' in answer)
            if item['category'] == 'safety' and item['topic'] == 'permits':
                self.assertTrue('online' in answer or 'ऑनलाइन' in answer)

    def test_changed_pack_is_rejected(self) -> None:
        with tempfile.TemporaryDirectory() as directory:
            modified = Path(directory) / 'changed.sqlite'
            shutil.copyfile(self.packs[0], modified)
            with sqlite3.connect(modified) as connection:
                connection.execute("UPDATE place SET name = 'Changed synthetic fixture' WHERE id = 1")
            with self.assertRaisesRegex(ValueError, 'differ from deterministic'):
                clean_data.validate(self.out / 'draft.jsonl', self.out / 'review_queue.csv', [modified, *self.packs[1:]])

    def test_unapproved_and_tampered_drafts_are_rejected(self) -> None:
        with self.assertRaisesRegex(ValueError, 'explicit yes approval'):
            clean_data.validate(self.out / 'draft.jsonl', self.out / 'review_queue.csv', self.packs)
        with tempfile.TemporaryDirectory() as directory:
            draft = Path(directory) / 'draft.jsonl'
            items = list(self.items)
            items[0] = {**items[0], 'messages': [dict(message) for message in items[0]['messages']]}
            items[0]['messages'][2]['content'] += ' fabricated'
            draft.write_text(''.join(json.dumps(item, ensure_ascii=False) + '\n' for item in items), encoding='utf-8')
            with self.assertRaisesRegex(ValueError, 'differ from deterministic'):
                clean_data.validate(draft, self.out / 'review_queue.csv', self.packs)

    def test_cleaner_requires_every_approval_and_never_overwrites(self) -> None:
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            review = root / 'review.csv'
            with (self.out / 'review_queue.csv').open(encoding='utf-8', newline='') as stream:
                reader = csv.DictReader(stream)
                rows = list(reader)
                fields = reader.fieldnames
            self.assertEqual(len(rows), 720)
            # This simulated approval is for fake test fixtures only, not human review.
            for row in rows:
                row['approved'] = 'yes'
            with review.open('w', encoding='utf-8', newline='') as stream:
                writer = csv.DictWriter(stream, fieldnames=fields)
                writer.writeheader()
                writer.writerows(rows)
            output = root / 'train.jsonl'
            command = [sys.executable, str(ROOT / 'training/clean_data.py')]
            for path in self.packs:
                command += ['--pack', str(path)]
            command += ['--draft', str(self.out / 'draft.jsonl'), '--review', str(review), '--output', str(output)]
            run = subprocess.run(command, capture_output=True, text=True, check=False)
            self.assertEqual(run.returncode, 0, run.stderr)
            result = pack_common.read_jsonl(output)
            self.assertEqual(len(result), 2000)
            self.assertTrue(all(set(item) == {'messages'} for item in result))
            before = output.read_bytes()
            self.assertNotEqual(subprocess.run(command, capture_output=True, text=True, check=False).returncode, 0)
            self.assertEqual(output.read_bytes(), before)
            rows[0]['question'] += ' changed'
            with review.open('w', encoding='utf-8', newline='') as stream:
                writer = csv.DictWriter(stream, fieldnames=fields)
                writer.writeheader()
                writer.writerows(rows)
            with self.assertRaisesRegex(ValueError, 'content was changed'):
                review_queue.require_approvals(review, self.items)

    def test_malformed_review_rows_fail_cleanly(self) -> None:
        with tempfile.TemporaryDirectory() as directory:
            review = Path(directory) / 'bad.csv'
            review.write_text(','.join(review_queue.FIELDS) + '\nmissing,columns\n', encoding='utf-8')
            with self.assertRaisesRegex(ValueError, 'malformed row'):
                review_queue.require_approvals(review, self.items)

    def test_spreadsheet_formula_prefix_is_escaped(self) -> None:
        for text in ('=1+1', '  +test', '@thing', '-cmd'):
            self.assertTrue(review_queue.spreadsheet_safe(text).startswith("'"))
        self.assertEqual(review_queue.spreadsheet_safe('safe'), 'safe')


if __name__ == '__main__':
    unittest.main()
