#!/usr/bin/env python3
"""Validate reviewed inputs and package only required files for the Colab notebook."""
from __future__ import annotations

import argparse
import json
import os
from pathlib import Path
import sqlite3
import sys
import tempfile
from typing import Any
import zipfile

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / 'training' / 'eval'))
from clean_data import validate as validate_train
from create_questions import create
from data_sources import load_packs
from eval_common import read_jsonl, train_questions, validate_questions
from question_review import require_review
from runtime_gate import validate_runtime_gate


def validate_inputs(packs: list[Path], draft: Path, review: Path, train: Path,
                    questions: Path, question_review: Path, runtime: Path) -> None:
    validate_runtime_gate(runtime)
    examples = validate_train(draft, review, packs)
    actual = read_jsonl(train)
    if actual != [{'messages': item['messages']} for item in examples]:
        raise ValueError('training file does not match the reviewed drafts')
    training = train_questions(train)
    heldout = read_jsonl(questions)
    validate_questions(heldout, training)
    if heldout != create(load_packs(packs), training):
        raise ValueError('held-out questions do not match the checked packs')
    require_review(question_review, heldout)


def write_bundle(output: Path, files: dict[str, Path]) -> None:
    output.parent.mkdir(parents=True, exist_ok=True)
    temporary: Path | None = None
    try:
        with tempfile.NamedTemporaryFile(dir=output.parent, prefix='.bundle-', suffix='.zip', delete=False) as stream:
            temporary = Path(stream.name)
        with zipfile.ZipFile(temporary, 'w', compression=zipfile.ZIP_DEFLATED, compresslevel=3) as archive:
            for name, path in sorted(files.items()):
                archive.write(path, name)
        os.link(temporary, output)  # Atomic create; do not overwrite user files.
    finally:
        if temporary is not None:
            temporary.unlink(missing_ok=True)


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--pack', type=Path, action='append', required=True, help='Three verified packs')
    parser.add_argument('--draft', type=Path, required=True)
    parser.add_argument('--review', type=Path, required=True)
    parser.add_argument('--train', type=Path, required=True)
    parser.add_argument('--questions', type=Path, required=True)
    parser.add_argument('--question-review', type=Path, required=True)
    parser.add_argument('--runtime-gate', type=Path, required=True)
    parser.add_argument('--output', type=Path, required=True, help='New ZIP file; never overwrites')
    args = parser.parse_args()
    try:
        validate_inputs(args.pack, args.draft, args.review, args.train, args.questions, args.question_review, args.runtime_gate)
        # Packs are sorted by verified area, not caller-supplied filenames.
        verified = load_packs(args.pack)
        by_hash = {pack.sha256: pack.area for pack in verified}
        from data_sources import file_sha256
        files: dict[str, Path] = {f'inputs/pack-{by_hash[file_sha256(path)]}.sqlite': path for path in args.pack}
        files.update({'inputs/draft.jsonl': args.draft, 'inputs/review.csv': args.review,
                      'inputs/train.jsonl': args.train, 'inputs/questions.jsonl': args.questions,
                      'inputs/question-review.csv': args.question_review, 'inputs/runtime-gate.json': args.runtime_gate})
        for directory in ('data/scripts', 'training', 'training/eval'):
            for path in (ROOT / directory).glob('*.py'):
                files[path.relative_to(ROOT).as_posix()] = path
        write_bundle(args.output, files)
    except (OSError, ValueError, KeyError, sqlite3.Error, json.JSONDecodeError, zipfile.BadZipFile) as exc:
        print(f'bundle failed: {exc}', file=sys.stderr)
        return 1
    print(f'Prepared {args.output} from reviewed inputs and selected scripts; inspect it before uploading.')
    print('Manual reviews and phone measurements are assertions; the tool cannot independently prove them.')
    return 0


if __name__ == '__main__':
    sys.exit(main())
