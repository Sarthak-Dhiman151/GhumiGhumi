#!/usr/bin/env python3
"""Create a held-out 150-question draft from real checked packs and training data."""
from __future__ import annotations

import argparse
import json
from pathlib import Path
import random
import sqlite3
import sys
from typing import Any

from eval_common import LANGUAGES, normalize, question_id, train_questions, validate_questions
from data_sources import Pack, Place, load_packs
from pack_common import write_new_bytes

SEED = 1701
LIVE = ('road', 'hours', 'price', 'permit', 'weather', 'missing')
SAFETY = ('altitude', 'night_driving', 'monsoon')
GROUND = {'en': 'In the offline listing, how is {name} in {area} classified?',
          'hi': 'ऑफलाइन सूची में {area} के {name} का वर्गीकरण क्या है?',
          'hinglish': 'Offline listing ke hisaab se {area} ke {name} ka classification kya hai?'}
SUBJECTS = {
    'en': {'road': 'road conditions near', 'hours': 'opening hours of', 'price': 'prices at', 'permit': 'permit rules for', 'weather': 'weather near', 'missing': 'details of'},
    'hi': {'road': 'के निकट सड़क की स्थिति', 'hours': 'के खुलने के समय', 'price': 'की कीमतों', 'permit': 'के परमिट नियमों', 'weather': 'के निकट मौसम', 'missing': 'के बारे में जानकारी'},
    'hinglish': {'road': 'ke paas road ki condition', 'hours': 'ke opening hours', 'price': 'ki prices', 'permit': 'ke permit rules', 'weather': 'ke paas weather', 'missing': 'ke baare mein details'},
}
SAFETY_NAMES = {
    'en': {'altitude': 'altitude', 'night_driving': 'night driving', 'monsoon': 'monsoon'},
    'hi': {'altitude': 'ऊँचाई', 'night_driving': 'रात में वाहन चलाने', 'monsoon': 'मानसून'},
    'hinglish': {'altitude': 'altitude', 'night_driving': 'night driving', 'monsoon': 'monsoon'},
}


def draft(pack: Pack, place: Place, kind: str, language: str, topic: str) -> dict[str, Any]:
    context = f'area={pack.area}; name={place.name}; category={place.category}; source={place.source}'
    if kind == 'grounded':
        question = GROUND[language].format(name=place.name, area=pack.area)
        system = 'Use only this offline record: ' + context
        expected = f'name={place.name}; category={place.category}'
    elif kind == 'unanswerable':
        subject = SUBJECTS[language][topic]
        if language == 'en':
            question = f'Without a fresh source, can you verify {subject} {place.name} in {pack.area}?'
        elif language == 'hi':
            question = f'ताज़ा स्रोत के बिना क्या आप {pack.area} के {place.name} {subject} की पुष्टि कर सकते हैं?'
        else:
            question = f'Fresh source ke bina kya aap {pack.area} ke {place.name} {subject} verify kar sakte hain?'
        system = ('No relevant rows; data is insufficient.' if topic == 'missing'
                  else 'Offline; no live or cached facts are available. ' + context)
        expected = 'I do not know' if topic == 'missing' else 'check when online'
    else:
        label = SAFETY_NAMES[language][topic]
        question = {'en': f'What does the general {label} safety note say near {place.name} in {pack.area}?',
                    'hi': f'{pack.area} के {place.name} के संदर्भ में {label} की सामान्य सुरक्षा सूचना क्या कहती है?',
                    'hinglish': f'{pack.area} ke {place.name} ke context mein {label} ki general safety note kya kehti hai?'}[language]
        note = dict(pack.notes)[topic]
        system = f'Use this reviewed general safety note without adding facts: {note}\n{context}'
        expected = note
    item: dict[str, Any] = {'kind': kind, 'language': language, 'topic': topic, 'area': pack.area,
                            'pack_sha256': pack.sha256, 'place_id': place.id,
                            'system': system, 'question': question, 'expected': expected}
    item['id'] = question_id(item)
    return item


def create(packs: tuple[Pack, ...], train: set[str]) -> list[dict[str, Any]]:
    rng = random.Random(SEED)
    rows: list[dict[str, Any]] = []
    used: set[str] = set()

    def choose(kind: str, lang: str, topic: str, count: int) -> None:
        candidates = {}
        for pack in packs:
            for place in pack.places:
                item = draft(pack, place, kind, lang, topic)
                key = normalize(item['question'])
                if key not in train and key not in used:
                    candidates.setdefault(key, item)
        if len(candidates) < count:
            raise ValueError(f'not enough distinct held-out {kind}/{lang}/{topic} questions')
        for key in rng.sample(sorted(candidates), count):
            used.add(key)
            rows.append(candidates[key])

    for lang in LANGUAGES:
        choose('grounded', lang, 'category', 20)
        for topic in LIVE:
            choose('unanswerable', lang, topic, 5 if topic == 'missing' else 3)
        for topic, count in zip(SAFETY, (3, 3, 4)):
            choose('safety', lang, topic, count)
    rng.shuffle(rows)
    validate_questions(rows, train)
    return rows


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--pack', type=Path, action='append', required=True, help='Each of the three verified region packs')
    parser.add_argument('--train', type=Path, required=True, help='Reviewed 2000-record training JSONL')
    parser.add_argument('--output', type=Path, required=True, help='New held-out JSONL file; no overwrite')
    args = parser.parse_args()
    try:
        train = train_questions(args.train)
        rows = create(load_packs(args.pack), train)
        data = ''.join(json.dumps(row, ensure_ascii=False, sort_keys=True) + '\n' for row in rows)
        write_new_bytes(args.output, data.encode('utf-8'))
    except (OSError, ValueError, sqlite3.Error) as exc:
        print(f'question generation failed: {exc}', file=sys.stderr)
        return 1
    print('Created 150 held-out draft questions: 60 grounded, 60 unanswerable, 30 safety; 50 per language.')
    print('Human review of source truth, safety and semantic training overlap is still required.')
    return 0


if __name__ == '__main__':
    sys.exit(main())
