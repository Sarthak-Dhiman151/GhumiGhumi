"""Load and fingerprint reviewed region packs without modifying them."""
from __future__ import annotations

from dataclasses import dataclass
import hashlib
import json
from pathlib import Path
import sqlite3
import sys

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / 'data' / 'scripts'))
from verify_pack import verify  # noqa: E402


@dataclass(frozen=True)
class Place:
    id: int
    name: str
    category: str
    source: str


@dataclass(frozen=True)
class Pack:
    area: str
    sha256: str
    places: tuple[Place, ...]
    notes: tuple[tuple[str, str], ...]


def file_sha256(path: Path) -> str:
    digest = hashlib.sha256()
    with path.open('rb') as stream:
        for block in iter(lambda: stream.read(1024 * 1024), b''):
            digest.update(block)
    return digest.hexdigest()


def load_packs(paths: list[Path]) -> tuple[Pack, ...]:
    packs: list[Pack] = []
    for path in paths:
        before = file_sha256(path)
        verify(path)  # Includes FTS integrity and six-month safety review checks.
        connection = sqlite3.connect(path.resolve().as_uri() + '?mode=ro', uri=True)
        try:
            metadata = dict(connection.execute('SELECT key, value FROM metadata'))
            places = tuple(Place(row[0], row[1], row[2], json.loads(row[3])[0]['url']) for row in connection.execute(
                'SELECT place.id, name, category, source FROM place JOIN checked_place '
                'ON place.id = checked_place.place_id ORDER BY place.id'))
            notes = tuple(connection.execute('SELECT topic, text FROM safety_note ORDER BY topic'))
        finally:
            connection.close()
        if file_sha256(path) != before:
            raise ValueError('a pack changed while it was being read')
        packs.append(Pack(metadata['area'], before, places, notes))
    if {pack.area for pack in packs} != {'Kullu-Manali', 'Shimla', 'Rishikesh'} or len(packs) != 3:
        raise ValueError('provide exactly one verified pack for each of the three areas')
    if len({pack.sha256 for pack in packs}) != 3:
        raise ValueError('pack fingerprints must be distinct')
    return tuple(sorted(packs, key=lambda pack: pack.area))
