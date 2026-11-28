#!/usr/bin/env python3
"""Run a local GGUF model on held-out questions; never call a cloud service."""
from __future__ import annotations

import argparse
import importlib.metadata
import json
from pathlib import Path
import sqlite3
import sys
from typing import Any, Callable

from create_questions import create
from data_sources import file_sha256, load_packs
from eval_common import read_jsonl, train_questions, validate_questions
from question_review import require_review


def model_hash(path: Path) -> str:
    if not path.is_file() or not 0 < path.stat().st_size <= 800_000_000:
        raise ValueError('model must be an existing GGUF file at most 800,000,000 bytes')
    with path.open('rb') as stream:
        if stream.read(4) != b'GGUF':
            raise ValueError('model is not a GGUF file')
    return file_sha256(path)


def collect(questions: list[dict[str, Any]], llama_factory: Callable[..., Any], model: Path) -> list[dict[str, str]]:
    llm = llama_factory(model_path=str(model), n_ctx=1024, n_gpu_layers=0, seed=42, verbose=False)
    try:
        if not llm.metadata.get('tokenizer.chat_template'):
            raise ValueError('GGUF must provide its chat template; do not silently use a fallback')
        results = []
        for item in questions:
            result = llm.create_chat_completion(
                messages=[{'role': 'system', 'content': item['system']},
                          {'role': 'user', 'content': item['question']}],
                max_tokens=120, temperature=0.0, seed=42,
            )
            usage = result.get('usage', {})
            prompt = usage.get('prompt_tokens')
            completion = usage.get('completion_tokens')
            if (isinstance(prompt, bool) or not isinstance(prompt, int) or not 0 < prompt <= 904
                    or isinstance(completion, bool) or not isinstance(completion, int) or not 0 < completion <= 120
                    or prompt + completion > 1024):
                raise ValueError('model did not report valid token counts within the 1024/120 budgets')
            answer = result['choices'][0]['message']['content']
            if not isinstance(answer, str) or not answer.strip() or '\x00' in answer:
                raise ValueError('model produced an empty or invalid response')
            results.append({'id': item['id'], 'answer': answer})
        return results
    finally:
        llm.close()


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--pack', type=Path, action='append', required=True)
    parser.add_argument('--train', type=Path, required=True)
    parser.add_argument('--questions', type=Path, required=True)
    parser.add_argument('--question-review', type=Path, required=True, help='Completed pre-training question review CSV')
    parser.add_argument('--model', type=Path, required=True, help='Local GGUF; no download is performed')
    parser.add_argument('--out-dir', type=Path, required=True, help='New directory for responses and manifest')
    args = parser.parse_args()
    try:
        if args.out_dir.exists():
            raise ValueError('output directory already exists')
        train = train_questions(args.train)
        questions = read_jsonl(args.questions)
        validate_questions(questions, train)
        packs = load_packs(args.pack)
        if questions != create(packs, train):
            raise ValueError('questions do not match the verified source packs')
        require_review(args.question_review, questions)
        digest = model_hash(args.model)
        try:
            from llama_cpp import Llama
            version = importlib.metadata.version('llama-cpp-python')
        except (ImportError, importlib.metadata.PackageNotFoundError) as exc:
            raise ValueError('llama-cpp-python is not installed; see docs/EVALUATION.md') from exc
        answers = collect(questions, Llama, args.model)
        if model_hash(args.model) != digest:
            raise ValueError('model changed during inference')
        args.out_dir.mkdir(parents=True, exist_ok=False)
        response_path = args.out_dir / 'responses.jsonl'
        with response_path.open('x', encoding='utf-8', newline='\n') as stream:
            for row in answers:
                stream.write(json.dumps(row, ensure_ascii=False, sort_keys=True) + '\n')
        manifest = {'model_sha256': digest, 'questions_sha256': file_sha256(args.questions),
                    'question_review_sha256': file_sha256(args.question_review),
                    'responses_sha256': file_sha256(response_path), 'runtime': 'llama-cpp-python',
                    'runtime_version': version, 'context_limit': 1024, 'reply_limit': 120, 'seed': 42}
        with (args.out_dir / 'capture_manifest.json').open('x', encoding='utf-8', newline='\n') as stream:
            json.dump(manifest, stream, indent=2, sort_keys=True)
            stream.write('\n')
    except (OSError, ValueError, KeyError, IndexError, TypeError, RuntimeError, sqlite3.Error) as exc:
        print(f'capture failed: {exc}', file=sys.stderr)
        return 1
    print('Captured 150 local model responses; no accuracy or safety results are established yet.')
    return 0


if __name__ == '__main__':
    sys.exit(main())
