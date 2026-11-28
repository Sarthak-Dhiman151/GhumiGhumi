#!/usr/bin/env python3
"""Check required region-pack fields, reviews, dates, and the SQLite FTS5 index."""
from __future__ import annotations

import argparse
import json
from pathlib import Path
import sqlite3
import sys
from typing import Any
from urllib.parse import urlparse

from build_pack import validate_notes
from pack_common import AREAS, article_url, clean_text, coordinate, iso_date, osm_url, utc_today


def verify(path: Path) -> tuple[int, int, int]:
    connection = sqlite3.connect(path.resolve().as_uri() + '?mode=ro', uri=True)
    try:
        if connection.execute('PRAGMA integrity_check').fetchone()[0] != 'ok':
            raise ValueError('SQLite integrity check failed')
        if connection.execute('PRAGMA foreign_key_check').fetchone():
            raise ValueError('foreign key check failed')
        metadata = dict(connection.execute('SELECT key, value FROM metadata'))
        area = metadata.get('area')
        if area not in AREAS:
            raise ValueError('invalid area metadata')
        clean_text(metadata.get('version'), 'version', True)
        if iso_date(metadata.get('build_date')) > utc_today():
            raise ValueError('build date is in the future')
        if metadata.get('source_format') != 'json-array-v1':
            raise ValueError('unknown source format')
        rows = connection.execute('SELECT id, name, category, lat, lon, district, source, updated_at FROM place').fetchall()
        if not rows:
            raise ValueError('pack has no places')
        seen = set()
        for _, name, category, lat, lon, district, source, updated in rows:
            clean_text(name, 'name', True)
            clean_text(category, 'category', True)
            coordinate(lat, 'lat', -90, 90)
            coordinate(lon, 'lon', -180, 180)
            if district != area or iso_date(updated) > utc_today():
                raise ValueError('invalid place area or date')
            sources: Any = json.loads(source)
            if not isinstance(sources, list) or not sources or not isinstance(sources[0], dict):
                raise ValueError('invalid source metadata')
            first = sources[0]
            url = osm_url(first.get('url'))
            if first.get('type') != 'openstreetmap' or first.get('licence') != 'ODbL' or url in seen:
                raise ValueError('invalid or duplicate OpenStreetMap source')
            seen.add(url)
            for item in sources[1:]:
                if not isinstance(item, dict):
                    raise ValueError('invalid article source')
                article = article_url(item.get('url'))
                source_type = item.get('type')
                revision = item.get('revision_id')
                if (source_type not in ('wikipedia', 'wikivoyage')
                    or not urlparse(article).hostname.endswith('.' + source_type + '.org')
                    or item.get('history_url') != article + '?action=history'
                    or item.get('licence') != 'CC BY-SA'
                    or isinstance(revision, bool) or not isinstance(revision, int) or revision <= 0):
                    raise ValueError('invalid article attribution')
        checked = connection.execute('SELECT place_id, checked_on FROM checked_place').fetchall()
        if len(checked) < 50:
            raise ValueError('fewer than 50 places marked manually checked')
        for _, checked_on in checked:
            if iso_date(checked_on) > utc_today():
                raise ValueError('place review date is in the future')
        notes = [dict(zip(('topic', 'text', 'reviewed_on'), row)) for row in
                 connection.execute('SELECT topic, text, reviewed_on FROM safety_note')]
        validate_notes(notes)
        # Run FTS5's external-content integrity check on a disposable in-memory copy,
        # so verification never writes to the user's pack.
        with sqlite3.connect(':memory:') as copy:
            connection.backup(copy)
            copy.execute("INSERT INTO place_fts(place_fts, rank) VALUES('integrity-check', 1)")
        return len(rows), len(checked), len(notes)
    finally:
        connection.close()


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('pack', type=Path, help='Existing SQLite pack to check without modifying it')
    args = parser.parse_args()
    try:
        places, checked, notes = verify(args.pack)
    except (OSError, ValueError, TypeError, sqlite3.Error, json.JSONDecodeError) as exc:
        print(f'check failed: {exc}', file=sys.stderr)
        return 1
    print(f'PASS: {places} complete place rows, {checked} marked manually checked, {notes} current safety notes; SQLite and FTS5 checks passed.')
    print('This does not independently verify source truth, human review, licensing or geographic boundaries.')
    return 0


if __name__ == '__main__':
    sys.exit(main())
