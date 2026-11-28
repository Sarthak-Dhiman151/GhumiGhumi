#!/usr/bin/env python3
"""Build a new SQLite region pack from reviewed, local JSONL inputs."""
from __future__ import annotations

import argparse
import json
import os
from pathlib import Path
import sqlite3
import sys
import tempfile
from typing import Any
from urllib.parse import urlparse

from pack_common import (AREAS, article_url, clean_text, coordinate, iso_date, osm_url,
                         read_jsonl, six_months_before, utc_today)
from pack_schema import create_schema

REQUIRED_TOPICS = {'altitude', 'night_driving', 'monsoon', 'permits'}


def validate_places(rows: list[dict[str, Any]], area: str) -> dict[str, dict[str, Any]]:
    result: dict[str, dict[str, Any]] = {}
    today = utc_today()
    for row in rows:
        source = osm_url(row.get('source'))
        if source in result:
            raise ValueError(f'duplicate OSM source: {source}')
        if row.get('district') != area:
            raise ValueError('place district does not match the selected area')
        updated = iso_date(row.get('updated_at'))
        if updated > today:
            raise ValueError('place updated_at cannot be in the future')
        result[source] = {
            'name': clean_text(row.get('name'), 'name', True),
            'name_hi': clean_text(row.get('name_hi'), 'name_hi'),
            'category': clean_text(row.get('category'), 'category', True),
            'lat': coordinate(row.get('lat'), 'lat', -90, 90),
            'lon': coordinate(row.get('lon'), 'lon', -180, 180),
            'updated_at': updated.isoformat(), 'summaries': [],
            'sources': [{'type': 'openstreetmap', 'url': source, 'licence': 'ODbL'}],
        }
    if not result:
        raise ValueError('place input is empty')
    return result


def apply_narratives(places: dict[str, dict[str, Any]], rows: list[dict[str, Any]]) -> None:
    seen = set()
    for row in rows:
        source = osm_url(row.get('osm_source'))
        if source not in places:
            raise ValueError(f'narrative references a missing place: {source}')
        url = article_url(row.get('article_url'))
        source_type = row.get('source_type')
        if source_type not in ('wikipedia', 'wikivoyage') or not urlparse(url).hostname.endswith('.' + source_type + '.org'):
            raise ValueError('narrative source type and URL do not match')
        if row.get('mapping_reviewed') is not True or row.get('licence') != 'CC BY-SA':
            raise ValueError('narrative requires reviewed mapping and CC BY-SA source metadata')
        revision = row.get('revision_id')
        if isinstance(revision, bool) or not isinstance(revision, int) or revision <= 0:
            raise ValueError('narrative needs a positive revision ID')
        if row.get('history_url') != url + '?action=history':
            raise ValueError('narrative history URL does not match its article')
        key = (source, url, revision)
        if key in seen:
            raise ValueError('duplicate narrative')
        seen.add(key)
        excerpt = clean_text(row.get('excerpt'), 'excerpt', True)
        extract = clean_text(row.get('source_extract'), 'source_extract', True)
        if excerpt not in extract:
            raise ValueError('narrative excerpt is not verbatim in its stored source extract')
        places[source]['summaries'].append(excerpt)
        places[source]['sources'].append({'type': source_type, 'url': url,
            'revision_id': revision, 'history_url': row['history_url'], 'licence': 'CC BY-SA'})


def validate_checks(rows: list[dict[str, Any]], places: dict[str, dict[str, Any]]) -> dict[str, str]:
    checked: dict[str, str] = {}
    for row in rows:
        source = osm_url(row.get('source'))
        if source not in places or source in checked:
            raise ValueError('reviewed place must exist and cannot be repeated')
        date = iso_date(row.get('checked_on'))
        if date > utc_today():
            raise ValueError('place review date cannot be in the future')
        checked[source] = date.isoformat()
    if len(checked) < 50:
        raise ValueError(f'at least 50 manually checked places are required; found {len(checked)}')
    return checked


def validate_notes(rows: list[dict[str, Any]]) -> list[tuple[str, str, str]]:
    notes: list[tuple[str, str, str]] = []
    seen: set[str] = set()
    today = utc_today()
    earliest = six_months_before(today)
    for row in rows:
        topic = clean_text(row.get('topic'), 'topic', True)
        text = clean_text(row.get('text'), 'text', True)
        date = iso_date(row.get('reviewed_on'))
        if not earliest <= date <= today:
            raise ValueError(f'safety note {topic} must be reviewed within the last six calendar months')
        if topic in seen:
            raise ValueError(f'duplicate safety topic: {topic}')
        seen.add(topic)
        notes.append((topic, text, date.isoformat()))
    if not REQUIRED_TOPICS.issubset(seen):
        raise ValueError('safety notes must cover: ' + ', '.join(sorted(REQUIRED_TOPICS)))
    return sorted(notes)


def build(path: Path, area: str, version: str, places: dict[str, dict[str, Any]],
          checked: dict[str, str], notes: list[tuple[str, str, str]]) -> None:
    connection = sqlite3.connect(path)
    try:
        connection.execute('PRAGMA foreign_keys=ON')
        create_schema(connection)
        with connection:
            connection.executemany('INSERT INTO metadata(key, value) VALUES (?, ?)', [
                ('area', area), ('version', version), ('build_date', utc_today().isoformat()),
                ('source_format', 'json-array-v1'),
            ])
            for idx, source in enumerate(sorted(places), 1):
                row = places[source]
                source_json = json.dumps(row['sources'], ensure_ascii=False, sort_keys=True, separators=(',', ':'))
                connection.execute('INSERT INTO place VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)',
                    (idx, row['name'], row['name_hi'] or None, row['category'], row['lat'], row['lon'],
                     area, None, '\n\n'.join(row['summaries']) or None, None, source_json, row['updated_at']))
                if source in checked:
                    connection.execute('INSERT INTO checked_place VALUES (?, ?)', (idx, checked[source]))
            connection.executemany('INSERT INTO safety_note(topic, text, reviewed_on) VALUES (?, ?, ?)', notes)
            # rank=1 checks the FTS index against its external-content table.
            connection.execute("INSERT INTO place_fts(place_fts, rank) VALUES('integrity-check', 1)")
    finally:
        connection.close()


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--area', choices=AREAS, required=True)
    parser.add_argument('--version', required=True, help='Pack version, e.g. 0.1-review')
    parser.add_argument('--places', type=Path, required=True, help='OSM JSONL from import_osm.py')
    parser.add_argument('--checked', type=Path, required=True, help='JSONL with source and checked_on for each manually checked place')
    parser.add_argument('--notes', type=Path, required=True, help='JSONL safety notes with topic, text, reviewed_on')
    parser.add_argument('--narratives', type=Path, action='append', default=[], help='Reviewed excerpt JSONL; may be supplied more than once')
    parser.add_argument('--output', type=Path, required=True, help='New SQLite file; existing files are never overwritten')
    args = parser.parse_args()
    temporary = None
    try:
        version = clean_text(args.version, 'version', True)
        places = validate_places(read_jsonl(args.places), args.area)
        narrative_rows = [row for path in args.narratives for row in read_jsonl(path)]
        apply_narratives(places, narrative_rows)
        checks = validate_checks(read_jsonl(args.checked), places)
        notes = validate_notes(read_jsonl(args.notes))
        args.output.parent.mkdir(parents=True, exist_ok=True)
        with tempfile.NamedTemporaryFile(dir=args.output.parent, prefix='.pack-', suffix='.sqlite', delete=False) as temp:
            temporary = Path(temp.name)
        build(temporary, args.area, version, places, checks, notes)
        os.link(temporary, args.output)  # Publishes atomically, and fails if output exists.
    except (OSError, ValueError, sqlite3.Error) as exc:
        print(f'build failed: {exc}', file=sys.stderr)
        return 1
    finally:
        if temporary is not None:
            temporary.unlink(missing_ok=True)
    print(f'Built {args.output}: {len(places)} places, {len(checks)} manually marked checked, {len(notes)} safety notes, {len(narrative_rows)} excerpts.')
    print('A completed build does not independently verify human review, source licences, or geographic scope.')
    return 0


if __name__ == '__main__':
    sys.exit(main())
