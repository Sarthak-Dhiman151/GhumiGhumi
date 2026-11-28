#!/usr/bin/env python3
"""Create a reviewed verbatim Wikipedia or Wikivoyage excerpt linked to an OSM object."""
from __future__ import annotations

import argparse
import json
from pathlib import Path
import sys
from urllib.parse import urlparse

from pack_common import article_url, clean_text, osm_url, write_new_jsonl


def extract_record(document: object, excerpt: str, osm: str, source: str) -> dict[str, object]:
    if not isinstance(document, dict) or not isinstance(document.get('query'), dict):
        raise ValueError('expected a MediaWiki API query response')
    pages = document['query'].get('pages')
    if isinstance(pages, dict):
        pages = list(pages.values())
    if not isinstance(pages, list) or len(pages) != 1 or not isinstance(pages[0], dict):
        raise ValueError('response must contain exactly one page')
    page = pages[0]
    url = article_url(page.get('fullurl'))
    if not urlparse(url).hostname.endswith('.' + source + '.org'):
        raise ValueError('article hostname does not match --source')
    text = clean_text(page.get('extract'), 'extract', required=True)
    quote = clean_text(excerpt, 'excerpt', required=True)
    if quote not in text:
        raise ValueError('the excerpt must appear verbatim in the downloaded article extract')
    revision = page.get('lastrevid')
    if isinstance(revision, bool) or not isinstance(revision, int) or revision <= 0:
        raise ValueError('article response must include a positive lastrevid')
    return {
        'osm_source': osm_url(osm), 'article_url': url, 'revision_id': revision,
        'history_url': url + '?action=history', 'excerpt': quote, 'source_extract': text, 'source_type': source,
        'licence': 'CC BY-SA', 'mapping_reviewed': True,
    }


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--input', type=Path, required=True, help='Single-page MediaWiki API JSON including extract, fullurl and lastrevid')
    parser.add_argument('--excerpt-file', type=Path, required=True, help='UTF-8 text copied verbatim from that extract')
    parser.add_argument('--osm-url', required=True, help='Canonical OSM URL of the reviewed matching place')
    parser.add_argument('--source', choices=('wikivoyage', 'wikipedia'), required=True)
    parser.add_argument('--reviewed', action='store_true', help='Confirm you checked the match, excerpt, source and attribution')
    parser.add_argument('--output', type=Path, required=True, help='New JSONL file; never overwrites an existing file')
    args = parser.parse_args()
    try:
        if not args.reviewed:
            raise ValueError('review the source, excerpt and place match, then supply --reviewed')
        with args.input.open(encoding='utf-8') as stream:
            document = json.load(stream)
        record = extract_record(document, args.excerpt_file.read_text(encoding='utf-8'), args.osm_url, args.source)
        write_new_jsonl(args.output, [record])
    except (OSError, ValueError, json.JSONDecodeError) as exc:
        print(f'import failed: {exc}', file=sys.stderr)
        return 1
    print('Imported one reviewed verbatim excerpt; verify licence obligations before distribution.')
    return 0


if __name__ == '__main__':
    sys.exit(main())
