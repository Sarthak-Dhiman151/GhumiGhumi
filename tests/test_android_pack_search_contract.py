"""Host checks for the Android search SQL against a synthetic builder schema.

This does not execute Kotlin, Android SQLite, or prove device FTS5 availability.
"""
from pathlib import Path
import re
import sqlite3
import sys
import unittest

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / 'data' / 'scripts'))
from pack_schema import create_schema  # noqa: E402

JAVA = ROOT / 'android/app/src/main/java/org/ghumighumi/app'


class AndroidPackSearchContractTest(unittest.TestCase):
    def setUp(self) -> None:
        self.db = sqlite3.connect(':memory:')
        create_schema(self.db)
        self.db.executemany('INSERT INTO metadata VALUES (?, ?)', [
            ('area', 'Kullu-Manali'), ('source_format', 'json-array-v1')])
        for number in range(1, 8):
            self.db.execute('INSERT INTO place VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)', (
                number, f'Synthetic Orchard {number}', 'नमूना', 'test', 1.0, 2.0,
                'Kullu-Manali', None, None, None, '[]', '2025-01-01'))
        text = (JAVA / 'RegionPackReader.kt').read_text()
        found = re.search(r'"""(SELECT p\.id, p\.name,.*?LIMIT \?)"""', text, re.DOTALL)
        self.assertIsNotNone(found, 'Android SQL must remain extractable for this host contract test')
        self.sql = found.group(1)

    def tearDown(self) -> None:
        self.db.close()

    def test_query_matches_the_actual_pack_schema_and_caps_results(self) -> None:
        rows = self.db.execute(self.sql, ('"Synthetic" AND "Orchard"', 'Kullu-Manali', '5')).fetchall()
        self.assertEqual(5, len(rows))
        self.assertTrue(all(row[1].startswith('Synthetic Orchard') for row in rows))
        self.assertEqual([], self.db.execute(self.sql, ('"missing"', 'Kullu-Manali', '5')).fetchall())
        self.assertEqual([], self.db.execute(self.sql, ('"Synthetic"', 'Shimla', '5')).fetchall())

    def test_operator_words_are_bound_as_literals_not_fts_operators(self) -> None:
        rows = self.db.execute(self.sql, ('"Synthetic" AND "OR" AND "missing"', 'Kullu-Manali', '5')).fetchall()
        self.assertEqual([], rows)

    def test_experiment_is_read_only_and_not_connected_to_travel_generation(self) -> None:
        reader = (JAVA / 'RegionPackReader.kt').read_text()
        policy = (JAVA / 'InferencePolicy.kt').read_text()
        self.assertIn('SQLiteDatabase.OPEN_READONLY', reader)
        self.assertIn('const val TRAVEL_GENERATION_ENABLED = false', policy)
        for name in ('MainActivity.kt', 'ChatScreen.kt', 'InferenceService.kt'):
            self.assertNotIn('RegionPackReader', (JAVA / name).read_text())


if __name__ == '__main__':
    unittest.main()
