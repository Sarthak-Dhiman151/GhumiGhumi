"""Validate held-out evaluation inputs without claiming semantic correctness."""
from __future__ import annotations

from collections import Counter
import hashlib
import json
from pathlib import Path
import sys
import unicodedata
from typing import Any

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import data_sources  # Loads the project data-script path.
from pack_common import read_jsonl

LANGUAGES = ('en', 'hi', 'hinglish')
KINDS = ('grounded', 'unanswerable', 'safety')
FIELDS = {'id', 'kind', 'language', 'topic', 'area', 'pack_sha256', 'place_id',
          'system', 'question', 'expected'}


def normalize(text: str) -> str:
    return ' '.join(unicodedata.normalize('NFKC', text).casefold().split())


def spreadsheet_safe(text: str) -> str:
    """Keep untrusted text from being interpreted as a spreadsheet formula."""
    return "'" + text if text.lstrip().startswith(("=", "+", "-", "@")) else text


def question_id(item: dict[str, Any]) -> str:
    payload = {key: value for key, value in item.items() if key != 'id'}
    data = json.dumps(payload, ensure_ascii=False, sort_keys=True, separators=(',', ':')).encode('utf-8')
    return hashlib.sha256(data).hexdigest()


def train_questions(path: Path) -> set[str]:
    rows = read_jsonl(path)
    if len(rows) != 2000:
        raise ValueError('training file must contain exactly 2000 records')
    result: set[str] = set()
    for row in rows:
        messages = row.get('messages')
        if set(row) != {'messages'} or not isinstance(messages, list) or len(messages) != 3:
            raise ValueError('training records must contain only three chat messages')
        if [m.get('role') if isinstance(m, dict) else None for m in messages] != ['system', 'user', 'assistant']:
            raise ValueError('invalid training message roles')
        if any(not isinstance(m.get('content'), str) or not m['content'].strip() for m in messages):
            raise ValueError('training message content must be non-empty text')
        result.add(normalize(messages[1]['content']))
    return result


def validate_questions(rows: list[dict[str, Any]], training: set[str]) -> None:
    if len(rows) != 150:
        raise ValueError('evaluation must contain exactly 150 questions')
    seen_ids: set[str] = set()
    seen_questions: set[str] = set()
    for item in rows:
        if set(item) != FIELDS or item['kind'] not in KINDS or item['language'] not in LANGUAGES:
            raise ValueError('invalid evaluation question schema')
        if any(not isinstance(item[field], str) or not item[field].strip()
               for field in ('id', 'topic', 'area', 'pack_sha256', 'system', 'question', 'expected')):
            raise ValueError('evaluation question fields must be non-empty text')
        if isinstance(item['place_id'], bool) or not isinstance(item['place_id'], int) or item['place_id'] <= 0:
            raise ValueError('invalid evaluation place id')
        normalized = normalize(item['question'])
        if item['id'] != question_id(item) or item['id'] in seen_ids or normalized in seen_questions:
            raise ValueError('duplicate or modified evaluation question')
        if normalized in training:
            raise ValueError('held-out question overlaps the training questions')
        seen_ids.add(item['id'])
        seen_questions.add(normalized)
    if Counter(item['language'] for item in rows) != {'en': 50, 'hi': 50, 'hinglish': 50}:
        raise ValueError('evaluation must contain 50 questions per language')
    if Counter(item['kind'] for item in rows) != {'grounded': 60, 'unanswerable': 60, 'safety': 30}:
        raise ValueError('evaluation category counts are invalid')
    if {item['area'] for item in rows} != {'Kullu-Manali', 'Shimla', 'Rishikesh'}:
        raise ValueError('evaluation must cover all three areas')
