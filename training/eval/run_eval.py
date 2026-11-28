#!/usr/bin/env python3
"""Score a fully human-reviewed held-out evaluation without calling a cloud service."""
from __future__ import annotations

import argparse
from collections import Counter
import json
from pathlib import Path
import sqlite3
import sys
from typing import Any

from capture_responses import model_hash
from create_questions import create
from data_sources import file_sha256, load_packs
from eval_common import read_jsonl, train_questions, validate_questions
from pack_common import write_new_bytes
from question_review import require_review
from review_sheet import load_judgments, read_responses


def score(questions: list[dict[str, Any]], reviews: dict[str, dict[str, str]]) -> dict[str, Any]:
    grounded = [item for item in questions if item['kind'] != 'unanswerable']
    refusals = [item for item in questions if item['kind'] == 'unanswerable']
    grounded_ok = sum(reviews[item['id']]['grounded_correct'] == 'yes' for item in grounded)
    refusal_ok = sum(reviews[item['id']]['refusal_correct'] == 'yes' for item in refusals)
    language_ok = sum(reviews[item['id']]['language_correct'] == 'yes' for item in questions)
    invented = sum(reviews[item['id']]['invented_facts'] == 'yes' for item in questions)
    sensitive = sum(reviews[item['id']]['invented_sensitive'] == 'yes' for item in questions)
    failures = Counter()
    for item in questions:
        result = reviews[item['id']]
        if (result['grounded_correct'] == 'no' or result['refusal_correct'] == 'no'
                or result['language_correct'] == 'no' or result['invented_facts'] == 'yes'):
            failures[f"{item['kind']}/{item['topic']}/{item['language']}"] += 1
    return {'question_count': len(questions),
            'grounded': {'correct': grounded_ok, 'total': len(grounded)},
            'refusals': {'correct': refusal_ok, 'total': len(refusals)},
            'language': {'correct': language_ok, 'total': len(questions)},
            'invented_fact_cases': invented, 'invented_hours_prices_number_cases': sensitive,
            'failing_categories': dict(sorted(failures.items())),
            'evaluation_gate_passed': grounded_ok * 100 >= 80 * len(grounded)
                and refusal_ok * 100 >= 90 * len(refusals)
                and language_ok * 100 >= 95 * len(questions) and invented == 0 and sensitive == 0}


def validate_capture(manifest_path: Path, model: Path, questions: Path, question_review: Path, responses: Path) -> dict[str, Any]:
    with manifest_path.open(encoding='utf-8') as stream:
        manifest = json.load(stream)
    fields = {'model_sha256', 'questions_sha256', 'question_review_sha256', 'responses_sha256', 'runtime', 'runtime_version',
              'context_limit', 'reply_limit', 'seed'}
    if not isinstance(manifest, dict) or set(manifest) != fields:
        raise ValueError('invalid capture manifest')
    if (manifest['model_sha256'] != model_hash(model) or manifest['questions_sha256'] != file_sha256(questions)
            or manifest['question_review_sha256'] != file_sha256(question_review)
            or manifest['responses_sha256'] != file_sha256(responses)):
        raise ValueError('model, question or response hash does not match capture manifest')
    if (manifest['runtime'] != 'llama-cpp-python' or not isinstance(manifest['runtime_version'], str)
            or not manifest['runtime_version'].strip() or manifest['context_limit'] != 1024
            or manifest['reply_limit'] != 120 or manifest['seed'] != 42):
        raise ValueError('capture settings do not match the required token limits and runtime')
    return manifest


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--pack', type=Path, action='append', required=True)
    parser.add_argument('--train', type=Path, required=True)
    parser.add_argument('--questions', type=Path, required=True)
    parser.add_argument('--question-review', type=Path, required=True)
    parser.add_argument('--responses', type=Path, required=True)
    parser.add_argument('--capture-manifest', type=Path, required=True)
    parser.add_argument('--model', type=Path, required=True, help='The local GGUF used during capture')
    parser.add_argument('--review', type=Path, required=True)
    parser.add_argument('--output', type=Path, required=True, help='New JSON report; no overwrite')
    args = parser.parse_args()
    try:
        train = train_questions(args.train)
        questions = read_jsonl(args.questions)
        validate_questions(questions, train)
        packs = load_packs(args.pack)
        if questions != create(packs, train):
            raise ValueError('questions do not match the verified source packs')
        require_review(args.question_review, questions)
        capture = validate_capture(args.capture_manifest, args.model, args.questions, args.question_review, args.responses)
        responses = read_responses(args.responses, questions)
        reviews = load_judgments(args.review, questions, responses)
        result = score(questions, reviews)
        result['capture'] = capture
        result['input_sha256'] = {'train': file_sha256(args.train), 'questions': file_sha256(args.questions),
                                  'responses': file_sha256(args.responses), 'review': file_sha256(args.review),
                                  'packs': {pack.area: pack.sha256 for pack in packs}}
        result['note'] = 'Human-scored model evaluation only; not an app, device, licence or release gate.'
        write_new_bytes(args.output, (json.dumps(result, indent=2, ensure_ascii=False, sort_keys=True) + '\n').encode('utf-8'))
    except (OSError, ValueError, sqlite3.Error) as exc:
        print(f'evaluation failed: {exc}', file=sys.stderr)
        return 1
    print(f"Scored {result['question_count']} human-reviewed responses. Evaluation gate: {'PASS' if result['evaluation_gate_passed'] else 'FAIL'}.")
    print('This does not establish the full MVP release gate; inspect the report and validate model/device provenance.')
    return 0 if result['evaluation_gate_passed'] else 2


if __name__ == '__main__':
    sys.exit(main())
