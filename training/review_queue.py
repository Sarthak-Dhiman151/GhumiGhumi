"""Define review rows and verify explicit approvals without collecting identities."""
from __future__ import annotations

import csv
from pathlib import Path
from typing import Any

FIELDS = ('id', 'category', 'language', 'pack_sha256', 'context', 'question', 'answer', 'approved')


def spreadsheet_safe(text: str) -> str:
    # Prevent spreadsheet programs interpreting untrusted source text as formulas.
    return "'" + text if text.lstrip().startswith(('=', '+', '-', '@')) else text


def review_row(item: dict[str, Any]) -> dict[str, str]:
    return {'id': item['id'], 'category': item['category'], 'language': item['language'],
            'pack_sha256': item['pack_sha256'], 'context': spreadsheet_safe(item['messages'][0]['content']),
            'question': spreadsheet_safe(item['messages'][1]['content']),
            'answer': spreadsheet_safe(item['messages'][2]['content']), 'approved': ''}


def write_review(path: Path, items: list[dict[str, Any]]) -> None:
    with path.open('x', encoding='utf-8', newline='') as stream:
        writer = csv.DictWriter(stream, fieldnames=FIELDS)
        writer.writeheader()
        writer.writerows(review_row(item) for item in items if item['review_required'])


def require_approvals(path: Path, items: list[dict[str, Any]]) -> None:
    expected = {item['id']: review_row(item) for item in items if item['review_required']}
    seen: set[str] = set()
    with path.open(encoding='utf-8', newline='') as stream:
        reader = csv.DictReader(stream)
        if reader.fieldnames != list(FIELDS):
            raise ValueError('review CSV has unexpected columns')
        for row in reader:
            if None in row or any(row.get(field) is None for field in FIELDS):
                raise ValueError('review CSV has a malformed row')
            record_id = row.get('id', '')
            if record_id not in expected or record_id in seen:
                raise ValueError('review CSV contains an unknown or duplicate ID')
            if any(row.get(field) != expected[record_id][field] for field in FIELDS if field != 'approved'):
                raise ValueError('review CSV content was changed; regenerate it from the original drafts')
            if row.get('approved', '').strip().lower() != 'yes':
                raise ValueError('every flagged example needs explicit yes approval')
            seen.add(record_id)
    if seen != set(expected):
        raise ValueError('review CSV is missing required examples')
