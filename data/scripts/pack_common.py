"""Shared validation and safe file helpers for offline region-pack scripts."""
from __future__ import annotations

import datetime as dt
import json
import math
import os
from pathlib import Path
import tempfile
from typing import Any
from urllib.parse import urlparse

AREAS = ('Kullu-Manali', 'Shimla', 'Rishikesh')
REQUIRED_PLACE = ('name', 'category', 'lat', 'lon', 'district', 'source', 'updated_at')


def iso_date(value: Any) -> dt.date:
    if not isinstance(value, str):
        raise ValueError('date must be YYYY-MM-DD')
    try:
        result = dt.date.fromisoformat(value)
    except ValueError as exc:
        raise ValueError('date must be YYYY-MM-DD') from exc
    if result.isoformat() != value:
        raise ValueError('date must be YYYY-MM-DD')
    return result


def utc_today() -> dt.date:
    return dt.datetime.now(dt.timezone.utc).date()


def six_months_before(date: dt.date) -> dt.date:
    import calendar
    month_index = date.year * 12 + date.month - 1 - 6
    year, month_index = divmod(month_index, 12)
    month = month_index + 1
    return dt.date(year, month, min(date.day, calendar.monthrange(year, month)[1]))


def clean_text(value: Any, field: str, required: bool = False) -> str:
    if value is None and not required:
        return ''
    if not isinstance(value, str) or '\x00' in value:
        raise ValueError(f'{field} must be text without NUL characters')
    text = value.strip()
    if required and not text:
        raise ValueError(f'{field} is required')
    return text


def coordinate(value: Any, field: str, lower: int, upper: int) -> float:
    if isinstance(value, bool) or not isinstance(value, (int, float)):
        raise ValueError(f'{field} must be a number')
    number = float(value)
    if not math.isfinite(number) or not lower <= number <= upper:
        raise ValueError(f'{field} is out of range')
    return number


def osm_url(value: Any) -> str:
    import re
    if not isinstance(value, str) or not re.fullmatch(r'https://www\.openstreetmap\.org/(node|way|relation)/[1-9][0-9]*', value):
        raise ValueError('source must be a canonical OpenStreetMap object URL')
    return value


def article_url(value: Any) -> str:
    import re
    if not isinstance(value, str):
        raise ValueError('article URL must be text')
    parsed = urlparse(value)
    if (parsed.scheme != 'https' or not parsed.hostname or parsed.netloc != parsed.hostname
            or not re.fullmatch(r'[a-z][a-z0-9-]{0,30}\.(wikivoyage|wikipedia)\.org', parsed.hostname)
            or not parsed.path.startswith('/wiki/') or not parsed.path[6:]
            or parsed.query or parsed.fragment):
        raise ValueError('article URL must be a canonical HTTPS Wikipedia or Wikivoyage article URL')
    return value


def read_jsonl(path: Path) -> list[dict[str, Any]]:
    records = []
    with path.open(encoding='utf-8') as stream:
        for line_number, line in enumerate(stream, 1):
            if not line.strip():
                continue
            try:
                item = json.loads(line)
            except json.JSONDecodeError as exc:
                raise ValueError(f'{path}:{line_number}: invalid JSON') from exc
            if not isinstance(item, dict):
                raise ValueError(f'{path}:{line_number}: expected an object')
            records.append(item)
    return records


def write_new_bytes(path: Path, data: bytes) -> None:
    """Publish complete data without overwriting an existing user file."""
    path.parent.mkdir(parents=True, exist_ok=True)
    name = ''
    try:
        with tempfile.NamedTemporaryFile(dir=path.parent, prefix='.guide-', delete=False) as temp:
            name = temp.name
            temp.write(data)
            temp.flush()
            os.fsync(temp.fileno())
        os.link(name, path)  # Exclusive creation on the destination filesystem.
    finally:
        if name:
            os.unlink(name)


def write_new_jsonl(path: Path, records: list[dict[str, Any]]) -> None:
    data = ''.join(json.dumps(row, ensure_ascii=False, sort_keys=True) + '\n' for row in records)
    write_new_bytes(path, data.encode('utf-8'))
