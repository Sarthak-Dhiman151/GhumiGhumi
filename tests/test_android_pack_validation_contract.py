"""SQL compatibility checks using a synthetic builder schema, not Android execution."""
from pathlib import Path
import re
import sqlite3
import sys
import unittest

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / 'data' / 'scripts'))
from pack_schema import create_schema  # noqa: E402

JAVA = ROOT / 'android/app/src/main/java/org/ghumighumi/app'


class PackValidationContractTest(unittest.TestCase):
    def setUp(self) -> None:
        self.db = sqlite3.connect(':memory:')
        create_schema(self.db)
        self.db.executemany('INSERT INTO metadata VALUES (?, ?)', [
            ('area', 'Kullu-Manali'), ('version', 'fixture'),
            ('build_date', '2025-04-01'), ('source_format', 'json-array-v1')])
        for number in range(1, 51):
            self.db.execute('INSERT INTO place VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)', (
                number, f'Synthetic {number}', None, 'test', 1.0, 2.0, 'Kullu-Manali',
                None, None, None, '[{"type":"synthetic"}]', '2025-03-01'))
            self.db.execute('INSERT INTO checked_place VALUES (?, ?)', (number, '2025-03-01'))
        self.db.executemany('INSERT INTO safety_note(topic,text,reviewed_on) VALUES (?,?,?)',
                            [(topic, 'Synthetic note', '2025-03-01') for topic in
                             ('altitude', 'night_driving', 'monsoon', 'permits')])
        self.source = (JAVA / 'RegionPackStructureValidator.kt').read_text()

    def tearDown(self) -> None:
        self.db.close()

    def test_android_statements_work_against_actual_builder_schema(self) -> None:
        statements = [
            ('SELECT key, value FROM metadata', ()),
            ('SELECT id, name, category, lat, lon, district, source, updated_at FROM place', ()),
            ('SELECT topic, text, reviewed_on FROM safety_note', ()),
            ('SELECT rowid FROM place_fts WHERE place_fts MATCH ? LIMIT 1', ('"probe"',)),
        ]
        for sql, args in statements:
            self.assertIn(sql, self.source)
            self.db.execute(sql, args).fetchall()
        match = re.search(r'"""(SELECT c\.place_id, c\.checked_on, p\.id FROM checked_place AS c.*?p\.id = c\.place_id)"""',
                          self.source, re.DOTALL)
        self.assertIsNotNone(match)
        self.assertEqual(50, len(self.db.execute(match.group(1)).fetchall()))
        self.assertEqual('ok', self.db.execute('PRAGMA quick_check(1)').fetchone()[0])

    def test_prototype_does_not_claim_content_authenticity_or_enable_travel(self) -> None:
        self.assertIn('not an authenticated catalogue', self.source)
        self.assertIn('not FTS index integrity or recall', self.source)
        self.assertIn('RegionPackStructureResult.SEARCH_UNAVAILABLE', self.source)
        self.assertIn('RegionPackDates.currentSafetyReview', self.source)
        self.assertIn('reviewCount < 50', self.source)
        self.assertIn('const val TRAVEL_GENERATION_ENABLED = false', (JAVA / 'InferencePolicy.kt').read_text())
        for name in ('MainActivity.kt', 'ChatScreen.kt', 'ExploreScreens.kt', 'InferenceService.kt'):
            self.assertNotIn('RegionPackStructureValidator', (JAVA / name).read_text())


if __name__ == '__main__':
    unittest.main()
