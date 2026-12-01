#!/usr/bin/env python3
"""Install the pinned Android sherpa-onnx runtime AAR; never downloads speech models."""
from __future__ import annotations
import argparse
import hashlib
from pathlib import Path
import sys
import urllib.request

URL = 'https://github.com/k2-fsa/sherpa-onnx/releases/download/v1.13.8/sherpa-onnx-static-link-onnxruntime-1.13.8.aar'
SHA256 = 'b22c3fc1b6a45666d28892bb2f7694beeb77a8362d7ebd77c1a5431ec9435471'
SIZE = 38691998
DEST = Path(__file__).resolve().parents[1] / 'android/app/libs/sherpa-onnx.aar'

def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.parse_args()
    temporary = DEST.with_suffix('.aar.part')
    try:
        if DEST.is_file() and DEST.stat().st_size == SIZE:
            digest = hashlib.sha256()
            with DEST.open('rb') as existing:
                while chunk := existing.read(65536):
                    digest.update(chunk)
            if digest.hexdigest() == SHA256:
                print('Pinned sherpa-onnx runtime already installed.'); return 0
        DEST.parent.mkdir(parents=True, exist_ok=True)
        digest = hashlib.sha256(); size = 0
        with urllib.request.urlopen(URL, timeout=120) as source, temporary.open('wb') as out:
            while chunk := source.read(65536):
                size += len(chunk)
                if size > SIZE: raise ValueError('Runtime exceeds expected size')
                digest.update(chunk); out.write(chunk)
        if size != SIZE or digest.hexdigest() != SHA256: raise ValueError('Runtime checksum or size mismatch')
        temporary.replace(DEST)
        print('Installed pinned sherpa-onnx runtime (no model weights downloaded).')
        return 0
    except (OSError, ValueError) as exc:
        temporary.unlink(missing_ok=True)
        print(f'Runtime setup failed: {exc}', file=sys.stderr); return 1

if __name__ == '__main__':
    sys.exit(main())
