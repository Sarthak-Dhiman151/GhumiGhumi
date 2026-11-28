"""Validate the manually recorded real-phone runtime-gate evidence for training."""
from __future__ import annotations

import math
from pathlib import Path
import json
import re
from typing import Any

from pack_common import iso_date, utc_today

FIELDS = {'device_model', 'android_version', 'ram_gb', 'abi', 'runtime', 'base_model',
          'model_sha256', 'model_size_bytes', 'quantization', 'measured_on',
          'real_phone', 'first_visible_token_seconds', 'tokens_per_second', 'peak_pss_bytes'}


def finite_number(value: Any) -> bool:
    return not isinstance(value, bool) and isinstance(value, (float, int)) and math.isfinite(value)


def validate_runtime_gate(path: Path) -> dict[str, Any]:
    with path.open(encoding='utf-8') as stream:
        gate = json.load(stream)
    if not isinstance(gate, dict) or set(gate) != FIELDS:
        raise ValueError('runtime-gate evidence has missing or unexpected fields')
    if not isinstance(gate['device_model'], str) or not gate['device_model'].strip():
        raise ValueError('device model is required')
    if not finite_number(gate['android_version']) or gate['android_version'] < 10:
        raise ValueError('Android 10 or later is required')
    if (gate['real_phone'] is not True or gate['ram_gb'] != 6 or isinstance(gate['ram_gb'], bool)
            or gate['abi'] != 'arm64-v8a' or gate['runtime'] != 'llama.cpp'):
        raise ValueError('a real 6 GB arm64 phone and llama.cpp are required')
    # This notebook is for the same QAT candidate used by the benchmark scaffold.
    if gate['base_model'] != 'gemma-3-1b-it-qat' or gate['quantization'] != 'Q4_0':
        raise ValueError('this notebook supports only the benchmarked Gemma 3 1B IT QAT Q4_0 candidate')
    if not isinstance(gate['model_sha256'], str) or not re.fullmatch(r'[0-9a-f]{64}', gate['model_sha256']):
        raise ValueError('a lowercase SHA-256 of the tested GGUF is required')
    if (isinstance(gate['model_size_bytes'], bool) or not isinstance(gate['model_size_bytes'], int)
            or not 0 < gate['model_size_bytes'] <= 800_000_000):
        raise ValueError('tested model must be at most 800,000,000 bytes')
    if iso_date(gate['measured_on']) > utc_today():
        raise ValueError('phone measurement date is in the future')
    if not finite_number(gate['first_visible_token_seconds']) or not 0 < gate['first_visible_token_seconds'] < 3:
        raise ValueError('first visible token must be measured under 3 seconds')
    if not finite_number(gate['tokens_per_second']) or gate['tokens_per_second'] < 8:
        raise ValueError('generation speed must be measured at least 8 tokens/second')
    if not finite_number(gate['peak_pss_bytes']) or not 0 < gate['peak_pss_bytes'] < 2_500_000_000:
        raise ValueError('peak generating PSS must be measured below 2.5 GB')
    return gate
