#!/usr/bin/env python3
"""Create a blank pre-training review sheet for held-out questions."""
from __future__ import annotations

import argparse
from pathlib import Path
import sqlite3
import sys

from create_questions import create
from data_sources import load_packs
from eval_common import read_jsonl, train_questions, validate_questions
from pack_common import write_new_bytes
from question_review import make_csv


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--pack', type=Path, action='append', required=True)
    parser.add_argument('--train', type=Path, required=True)
    parser.add_argument('--questions', type=Path, required=True)
    parser.add_argument('--output', type=Path, required=True, help='New ungraded question-review CSV')
    args = parser.parse_args()
    try:
        train = train_questions(args.train)
        questions = read_jsonl(args.questions)
        validate_questions(questions, train)
        if questions != create(load_packs(args.pack), train):
            raise ValueError('questions do not match the verified source packs')
        write_new_bytes(args.output, make_csv(questions))
    except (OSError, ValueError, sqlite3.Error) as exc:
        print(f'question review preparation failed: {exc}', file=sys.stderr)
        return 1
    print('Prepared 150 unreviewed held-out questions; none are approved yet.')
    return 0


if __name__ == '__main__':
    sys.exit(main())
