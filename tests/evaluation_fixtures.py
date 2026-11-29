"""Synthetic temporary packs for safety-evaluation tests, never real travel data."""
from pathlib import Path
import sys

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / 'data' / 'scripts'))
import build_pack  # noqa: E402
import pack_common  # noqa: E402


def make_pack(path: Path, area: str) -> None:
    rows = [{'name': f'Fixture {index}', 'name_hi': '', 'category': 'amenity=test',
             'lat': 0.0, 'lon': 0.0, 'district': area,
             'source': f'https://www.openstreetmap.org/node/{index}', 'updated_at': '2020-01-01'}
            for index in range(1, 51)]
    places = build_pack.validate_places(rows, area)
    today = pack_common.utc_today().isoformat()
    checks = {row['source']: today for row in rows}
    notes = [(topic, 'Synthetic fixture only. Not safety advice.', today)
             for topic in sorted(build_pack.REQUIRED_TOPICS)]
    build_pack.build(path, area, 'synthetic-test', places, checks, notes)
