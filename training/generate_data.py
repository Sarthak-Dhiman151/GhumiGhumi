#!/usr/bin/env python3
"""Generate deterministic draft chat examples and a mandatory review queue."""
from __future__ import annotations

import argparse
import json
from pathlib import Path
import sqlite3
import sys

from data_sources import load_packs
from example_builder import SEED, build_drafts
from review_queue import write_review


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--pack', type=Path, action='append', required=True, help='Verified area pack; provide exactly three times')
    parser.add_argument('--out-dir', type=Path, required=True, help='New directory for draft.jsonl and review_queue.csv; must not already exist')
    args = parser.parse_args()
    try:
        packs = load_packs(args.pack)
        examples = build_drafts(packs)
        args.out_dir.mkdir(parents=True, exist_ok=False)
        with (args.out_dir / 'draft.jsonl').open('x', encoding='utf-8', newline='\n') as stream:
            for item in examples:
                stream.write(json.dumps(item, ensure_ascii=False, sort_keys=True) + '\n')
        write_review(args.out_dir / 'review_queue.csv', examples)
    except (OSError, ValueError, sqlite3.Error) as exc:
        print(f'generation failed: {exc}', file=sys.stderr)
        return 1
    review_count = sum(item['review_required'] for item in examples)
    print(f'Generated {len(examples)} drafts and {review_count} mandatory reviews (seed {SEED}).')
    print('Drafts are not approved training data; source truth and safety require human review.')
    return 0


if __name__ == '__main__':
    sys.exit(main())
