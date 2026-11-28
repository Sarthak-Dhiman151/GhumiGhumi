#!/usr/bin/env python3
"""Write an intentionally incomplete template for real-phone measurements."""
from __future__ import annotations

import argparse
import json
from pathlib import Path
import sys

import data_sources  # Adds the project data-script directory to the import path.
from pack_common import write_new_bytes


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--output', type=Path, required=True, help='New JSON template; never overwrites')
    args = parser.parse_args()
    template = {'device_model': None, 'android_version': None, 'ram_gb': None, 'abi': None,
                'runtime': 'llama.cpp', 'base_model': 'gemma-3-1b-it-qat',
                'model_sha256': None, 'model_size_bytes': None, 'quantization': 'Q4_0',
                'measured_on': None, 'real_phone': None, 'first_visible_token_seconds': None,
                'tokens_per_second': None, 'peak_pss_bytes': None}
    try:
        write_new_bytes(args.output, (json.dumps(template, indent=2, sort_keys=True) + '\n').encode('utf-8'))
    except OSError as exc:
        print(f'could not create template: {exc}', file=sys.stderr)
        return 1
    print(f'Wrote {args.output}. Null fields are unmeasured; fill them only from real evidence.')
    return 0


if __name__ == '__main__':
    sys.exit(main())
