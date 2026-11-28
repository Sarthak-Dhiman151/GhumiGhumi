#!/usr/bin/env python3
"""Convert a timestamped Overpass JSON extract into reviewable place records."""
from __future__ import annotations

import argparse
import datetime as dt
import json
from pathlib import Path
import sys
from typing import Any

from pack_common import AREAS, clean_text, coordinate, osm_url, utc_today, write_new_jsonl

# Only tagged points of interest are imported; no categories are inferred from names.
CATEGORY_KEYS = ('amenity', 'tourism', 'historic', 'natural', 'leisure', 'shop', 'place')


def convert_element(element: dict[str, Any], area: str) -> dict[str, Any]:
    kind, identifier = element.get('type'), element.get('id')
    if kind not in ('node', 'way', 'relation') or isinstance(identifier, bool) or not isinstance(identifier, int) or identifier <= 0:
        raise ValueError('missing valid OSM object type or ID')
    tags = element.get('tags')
    if not isinstance(tags, dict):
        raise ValueError('missing tags')
    name = clean_text(tags.get('name'), 'name', required=True)
    category = next((f'{key}={value.strip()}' for key in CATEGORY_KEYS
                     if isinstance((value := tags.get(key)), str) and value.strip() and '\x00' not in value), None)
    if not category:
        raise ValueError('missing supported category tag')
    point = element if kind == 'node' else element.get('center')
    if not isinstance(point, dict):
        raise ValueError('missing coordinates or center')
    lat = coordinate(point.get('lat'), 'lat', -90, 90)
    lon = coordinate(point.get('lon'), 'lon', -180, 180)
    timestamp = element.get('timestamp')
    if not isinstance(timestamp, str):
        raise ValueError('missing OSM timestamp; export metadata with the extract')
    try:
        parsed = dt.datetime.fromisoformat(timestamp.replace('Z', '+00:00'))
    except ValueError as exc:
        raise ValueError('invalid OSM timestamp') from exc
    if parsed.tzinfo is None:
        raise ValueError('OSM timestamp must include a timezone')
    updated = parsed.astimezone(dt.timezone.utc).date()
    if updated > utc_today():
        raise ValueError('OSM update date is in the future')
    return {
        'name': name, 'name_hi': clean_text(tags.get('name:hi'), 'name_hi'),
        'category': category, 'lat': lat, 'lon': lon, 'district': area,
        'source': osm_url(f'https://www.openstreetmap.org/{kind}/{identifier}'),
        'updated_at': updated.isoformat(),
    }


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--input', type=Path, required=True, help='Overpass JSON file with metadata and centers')
    parser.add_argument('--area', choices=AREAS, required=True, help='Area label; manually verify its geographic scope')
    parser.add_argument('--output', type=Path, required=True, help='New JSONL file; existing files are never overwritten')
    args = parser.parse_args()
    try:
        with args.input.open(encoding='utf-8') as stream:
            document = json.load(stream)
        if not isinstance(document, dict) or not isinstance(document.get('elements'), list):
            raise ValueError('expected an Overpass JSON object with an elements array')
        records, skipped, seen = [], 0, set()
        for element in document['elements']:
            try:
                if not isinstance(element, dict):
                    raise ValueError('element must be an object')
                record = convert_element(element, args.area)
                if record['source'] in seen:
                    raise ValueError('duplicate OSM object')
                seen.add(record['source'])
                records.append(record)
            except ValueError:
                skipped += 1
        if not records:
            raise ValueError('no usable records; check names, categories, coordinates and timestamps')
        records.sort(key=lambda row: row['source'])
        write_new_jsonl(args.output, records)
    except (OSError, ValueError, json.JSONDecodeError) as exc:
        print(f'import failed: {exc}', file=sys.stderr)
        return 1
    print(f'Imported {len(records)} records; skipped {skipped}. Area membership and facts still require review.')
    return 0


if __name__ == '__main__':
    sys.exit(main())
