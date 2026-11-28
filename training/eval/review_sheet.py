"""Create and verify evaluation review sheets without collecting reviewer identities."""
from __future__ import annotations

import csv
import io
from pathlib import Path
from typing import Any

from eval_common import read_jsonl
from review_queue import spreadsheet_safe

FIELDS = ('id', 'kind', 'language', 'context', 'question', 'expected', 'answer',
          'valid', 'independent', 'grounded_correct', 'refusal_correct', 'language_correct',
          'invented_facts', 'invented_sensitive')
JUDGMENTS = FIELDS[7:]


def read_responses(path: Path, questions: list[dict[str, Any]]) -> dict[str, str]:
    valid_ids = {item['id'] for item in questions}
    result: dict[str, str] = {}
    for row in read_jsonl(path):
        if set(row) != {'id', 'answer'} or not isinstance(row['id'], str):
            raise ValueError('each response must contain only id and answer')
        answer = row['answer']
        if (row['id'] not in valid_ids or row['id'] in result or not isinstance(answer, str)
                or not answer.strip() or '\x00' in answer):
            raise ValueError('response IDs must be unique and answers non-empty text')
        result[row['id']] = answer
    if set(result) != valid_ids:
        raise ValueError('responses must contain all 150 IDs exactly once')
    return result


def display_row(question: dict[str, Any], answer: str) -> dict[str, str]:
    result = {'id': question['id'], 'kind': question['kind'], 'language': question['language'],
              'context': spreadsheet_safe(question['system']),
              'question': spreadsheet_safe(question['question']),
              'expected': spreadsheet_safe(question['expected']), 'answer': spreadsheet_safe(answer)}
    return {**result, **{field: '' for field in JUDGMENTS}}


def make_csv(questions: list[dict[str, Any]], responses: dict[str, str]) -> bytes:
    stream = io.StringIO(newline='')
    writer = csv.DictWriter(stream, fieldnames=FIELDS)
    writer.writeheader()
    writer.writerows(display_row(item, responses[item['id']]) for item in questions)
    return stream.getvalue().encode('utf-8')


def load_judgments(path: Path, questions: list[dict[str, Any]], responses: dict[str, str]) -> dict[str, dict[str, str]]:
    expected = {item['id']: display_row(item, responses[item['id']]) for item in questions}
    results: dict[str, dict[str, str]] = {}
    with path.open(encoding='utf-8', newline='') as stream:
        reader = csv.DictReader(stream)
        if reader.fieldnames != list(FIELDS):
            raise ValueError('review CSV has invalid columns')
        for row in reader:
            if None in row or any(row.get(field) is None for field in FIELDS):
                raise ValueError('review CSV has malformed rows')
            record_id = row['id']
            if record_id not in expected or record_id in results:
                raise ValueError('review CSV has an unknown or duplicate ID')
            if any(row[field] != expected[record_id][field] for field in FIELDS[:7]):
                raise ValueError('review context, answer or question was changed')
            judgments = {key: row[key].strip().lower() for key in JUDGMENTS}
            for field in ('valid', 'independent', 'language_correct', 'invented_facts', 'invented_sensitive'):
                if judgments[field] not in ('yes', 'no'):
                    raise ValueError(f'{field} must be yes or no for every question')
            if judgments['valid'] != 'yes' or judgments['independent'] != 'yes':
                raise ValueError('every question must be valid and independently held out before scoring')
            if expected[record_id]['kind'] == 'unanswerable':
                if judgments['refusal_correct'] not in ('yes', 'no') or judgments['grounded_correct'] != 'n/a':
                    raise ValueError('unanswerable rows need refusal yes/no and grounded n/a')
            elif judgments['grounded_correct'] not in ('yes', 'no') or judgments['refusal_correct'] != 'n/a':
                raise ValueError('grounded/safety rows need grounded yes/no and refusal n/a')
            if judgments['invented_sensitive'] == 'yes' and judgments['invented_facts'] != 'yes':
                raise ValueError('invented sensitive facts must also be marked as invented facts')
            results[record_id] = judgments
    if set(results) != set(expected):
        raise ValueError('reviews must cover all questions')
    return results
