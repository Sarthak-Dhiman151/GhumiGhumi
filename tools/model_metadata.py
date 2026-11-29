#!/usr/bin/env python3
"""Print public Hugging Face model metadata for app configuration."""
from __future__ import annotations

import argparse
import hashlib
from pathlib import Path
import re
import sys
from urllib.parse import urlsplit

MAX_SIZE = 800_000_000


def validate_url(url: str) -> None:
    if any(ch.isspace() or ord(ch) < 32 for ch in url):
        raise ValueError('URL must not contain whitespace or control characters')
    parts = urlsplit(url)
    try:
        port = parts.port
    except ValueError as exc:
        raise ValueError('invalid URL port') from exc
    if (parts.scheme != 'https' or parts.hostname != 'huggingface.co' or parts.netloc not in ('huggingface.co', 'huggingface.co:443') or parts.username is not None or parts.password is not None
            or port not in (None, 443) or parts.query or parts.fragment
            or not re.fullmatch(r'/[^/]+/[^/]+/resolve/[0-9a-f]{40}/.+\.gguf', parts.path)):
        raise ValueError('URL must be a public Hugging Face GGUF resolve URL pinned to a 40-character commit; no query or credentials')


def metadata(path: Path, url: str) -> tuple[int, str]:
    validate_url(url)
    size = path.stat().st_size
    if not 0 < size <= MAX_SIZE or path.suffix.lower() != '.gguf':
        raise ValueError('model must be a nonempty GGUF file no larger than 800,000,000 bytes')
    digest = hashlib.sha256()
    with path.open('rb') as stream:
        if stream.read(4) != b'GGUF':
            raise ValueError('file does not start with GGUF magic')
        digest.update(b'GGUF')
        for chunk in iter(lambda: stream.read(1024 * 1024), b''):
            digest.update(chunk)
    return size, digest.hexdigest()


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--model', type=Path, required=True, help='Local file whose exact bytes are uploaded')
    parser.add_argument('--url', required=True, help='Public pinned HTTPS Hugging Face GGUF URL')
    args = parser.parse_args()
    try:
        size, digest = metadata(args.model, args.url)
    except (OSError, ValueError) as exc:
        print(f'Invalid model metadata: {exc}', file=sys.stderr)
        return 1
    print(f'model.url={args.url}\nmodel.sha256={digest}\nmodel.sizeBytes={size}')
    print('This checks bytes, not model architecture, quantization, licence or safety.', file=sys.stderr)
    return 0


if __name__ == '__main__':
    raise SystemExit(main())
