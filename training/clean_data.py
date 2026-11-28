#!/usr/bin/env python3
"""Validate source-grounded drafts and require reviews before writing training JSONL."""
from __future__ import annotations

import argparse
import json
from pathlib import Path
import sqlite3
import sys
from typing import Any

from data_sources import load_packs
from example_builder import build_drafts, identity
from review_queue import require_approvals
from pack_common import read_jsonl, write_new_bytes


def canonical(value: Any) -> str:
    return json.dumps(value, ensure_ascii=False, sort_keys=True, separators=(',', ':'))


def validate(draft: Path, review: Path, paths: list[Path]) -> list[dict[str, Any]]:
    expected = build_drafts(load_packs(paths))
    actual = read_jsonl(draft)
    if len(actual) != len(expected) or any(canonical(a) != canonical(b) for a, b in zip(actual, expected)):
        raise ValueError('drafts differ from deterministic source-grounded examples; restore inputs and regenerate')
    identifiers = [identity(item['messages']) for item in actual]
    if len(set(identifiers)) != len(identifiers):
        raise ValueError('duplicate examples are not permitted')
    require_approvals(review, expected)
    return actual


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--pack', type=Path, action='append', required=True, help='The same three verified packs used for drafting')
    parser.add_argument('--draft', type=Path, required=True, help='Generated draft.jsonl')
    parser.add_argument('--review', type=Path, required=True, help='Review CSV with explicit yes in every required row')
    parser.add_argument('--output', type=Path, required=True, help='New training JSONL file; existing files are never overwritten')
    args = parser.parse_args()
    try:
        items = validate(args.draft, args.review, args.pack)
        result = ''.join(json.dumps({'messages': item['messages']}, ensure_ascii=False, sort_keys=True) + '\n' for item in items)
        write_new_bytes(args.output, result.encode('utf-8'))
    except (OSError, ValueError, sqlite3.Error) as exc:
        print(f'validation failed: {exc}', file=sys.stderr)
        return 1
    print(f'Validated {len(items)} distinct reviewed-source examples and wrote {args.output}.')
    print('Human approval is recorded, but semantic safety and model-token limits still require independent verification.')
    return 0


if __name__ == '__main__':
    sys.exit(main())
