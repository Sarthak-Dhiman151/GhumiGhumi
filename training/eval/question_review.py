"""Create and check human validation of held-out question quality and independence."""
from __future__ import annotations

import csv
import io
from pathlib import Path
from typing import Any

from review_queue import spreadsheet_safe

FIELDS = ('id', 'kind', 'language', 'context', 'question', 'expected', 'valid', 'independent')


def row_for(item: dict[str, Any]) -> dict[str, str]:
    return {'id': item['id'], 'kind': item['kind'], 'language': item['language'],
            'context': spreadsheet_safe(item['system']), 'question': spreadsheet_safe(item['question']),
            'expected': spreadsheet_safe(item['expected']), 'valid': '', 'independent': ''}


def make_csv(items: list[dict[str, Any]]) -> bytes:
    stream = io.StringIO(newline='')
    writer = csv.DictWriter(stream, fieldnames=FIELDS)
    writer.writeheader()
    writer.writerows(row_for(item) for item in items)
    return stream.getvalue().encode('utf-8')


def require_review(path: Path, items: list[dict[str, Any]]) -> None:
    expected = {item['id']: row_for(item) for item in items}
    seen: set[str] = set()
    with path.open(encoding='utf-8', newline='') as stream:
        reader = csv.DictReader(stream)
        if reader.fieldnames != list(FIELDS):
            raise ValueError('question-review CSV has invalid columns')
        for row in reader:
            if None in row or any(row.get(field) is None for field in FIELDS):
                raise ValueError('question-review CSV has malformed rows')
            record_id = row['id']
            if record_id not in expected or record_id in seen:
                raise ValueError('question-review CSV contains an unknown or duplicate ID')
            if any(row[field] != expected[record_id][field] for field in FIELDS[:6]):
                raise ValueError('question-review content was changed')
            if row['valid'].strip().lower() != 'yes' or row['independent'].strip().lower() != 'yes':
                raise ValueError('every evaluation question requires valid and independent review')
            seen.add(record_id)
    if seen != set(expected):
        raise ValueError('question-review CSV must include all 150 questions')
