"""Build deterministic draft examples with source provenance and review flags."""
from __future__ import annotations

from collections import Counter
import hashlib
import json
import random
from typing import Any

from data_sources import Pack, Place
from templates import LANGUAGES, SAFETY_TOPICS, TOOLS, TOPICS, render

SEED = 42


def identity(messages: list[dict[str, str]]) -> str:
    raw = json.dumps(messages, ensure_ascii=False, sort_keys=True, separators=(',', ':')).encode('utf-8')
    return hashlib.sha256(raw).hexdigest()


def candidate(pack: Pack, place: Place, category: str, language: str, variant: int, topic: str) -> dict[str, Any]:
    messages = render(pack, place, category, language, variant, topic)
    return {'id': identity(messages), 'category': category, 'language': language, 'topic': topic,
            'pack_sha256': pack.sha256, 'place_id': place.id, 'variant': variant, 'messages': messages}


def build_drafts(packs: tuple[Pack, ...]) -> list[dict[str, Any]]:
    rng = random.Random(SEED)
    records: list[dict[str, Any]] = []
    used: set[str] = set()

    def choose(kind: str, language: str, topic: str, variants: range, count: int) -> None:
        unique: dict[str, dict[str, Any]] = {}
        for pack in packs:
            for place in pack.places:
                for variant in variants:
                    item = candidate(pack, place, kind, language, variant, topic)
                    unique.setdefault(item['id'], item)
        available = [item for key, item in sorted(unique.items()) if key not in used]
        if len(available) < count:
            raise ValueError(f'not enough distinct {kind}/{language}/{topic} examples; do not duplicate or invent facts')
        for item in rng.sample(available, count):
            records.append(item)
            used.add(item['id'])

    for lang, count in zip(LANGUAGES, (280, 210, 210)):
        choose('grounded', lang, '', range(4), count)
    for kind, topics in [('unknown', TOPICS), ('safety', SAFETY_TOPICS), ('tool', TOOLS)]:
        for topic in topics:
            for lang, count in zip(LANGUAGES, (40, 30, 30)):
                choose(kind, lang, topic, range(2 if kind == 'unknown' else 1), count)

    if Counter(item['category'] for item in records) != {'grounded': 700, 'unknown': 600, 'safety': 400, 'tool': 300}:
        raise AssertionError('incorrect category counts')
    other_ids = sorted(item['id'] for item in records if item['category'] != 'safety')
    sampled = set(rng.sample(other_ids, len(other_ids) // 5))
    for item in records:
        item['review_required'] = item['category'] == 'safety' or item['id'] in sampled
    rng.shuffle(records)
    return records
