# Data-pack tools — preparatory work, not accepted packs

These scripts use Python 3.10+ and its standard-library SQLite with FTS5. **No real extracts, reviewed safety notes, checked-place lists or production packs are included.** The Phase 1 real-phone gate is still pending; this work does not change or pass it. Phase 2 cannot pass until every region has real verified data and the required human review.

## What the tools do

- `import_osm.py` reads an **Overpass JSON** extract with `elements`, timestamps (`out meta`) and centers for ways/relations (`out center`). Overpass is an interface for retrieving OSM objects; a center is a coordinate supplied by the extract, not computed or guessed by this script. Named objects with supported category tags and coordinates are converted to JSONL; invalid/missing rows are skipped and counted. The user-assigned area is not a geometric boundary check.
- `import_wikivoyage.py` accepts a single-page MediaWiki API response with `extract`, `fullurl` and `lastrevid`, for either Wikivoyage or Wikipedia. JSONL means one JSON object per line. The script checks that the excerpt is verbatim and includes the source extract in the intermediate JSONL so the builder can check again; a human must verify that the article refers to the selected OSM object, that the source/revision is correct, and that the text is suitable. The full source extract is not included in the SQLite pack.
- `build_pack.py` validates inputs and builds a new SQLite file, with `place`, `place_fts`, `safety_note` and `live_cache`, plus metadata and checked-place records. FTS5 is SQLite's full-text search; insert, update and delete triggers keep it in sync. The `source` column is a JSON array preserving OSM and article URLs, revision IDs and article-history links for attribution.
- `verify_pack.py` checks required fields, review counts, safety-note dates, SQLite integrity and the FTS5 index. It checks a copy of the index in memory and does not modify the pack. It cannot prove a human actually checked a place, that a claim is true, that an OSM feature is within the intended area, or that licences are satisfied.

A pack build requires at least 50 distinct source URLs marked as manually checked and four reviewed safety topics. Notes older than six calendar months or dated in the future are rejected. Builds and imports never overwrite an existing destination; choose a new filename. Area `Rishikesh` is a coverage label in the required `district` column, not a claim about its administrative district.

## Prepare inputs safely

1. Obtain a current, properly attributed OSM extract for each area from a trusted source. For Overpass JSON include object metadata and centers; otherwise the importer skips objects without timestamps or coordinates. Check boundary coverage and verify important places against their original OSM objects. Do not add coordinates or names by guesswork. Downloaded data belongs in `data/raw/`, which Git ignores.
2. For each area, make a UTF-8 JSONL review file containing **only** OSM objects you personally checked. Each line has two fields: `source` (the exact canonical OSM URL emitted by the importer) and `checked_on` (the actual review date as `YYYY-MM-DD`). You must check at least 50 distinct key places. A filled-in review file is a human assertion, not proof.
3. Prepare a UTF-8 safety-notes JSONL file with one object per line and fields `topic`, `text`, `reviewed_on`. Required topic identifiers are `altitude`, `night_driving`, `monsoon`, and `permits`. Write and independently review real safety information and helplines from authoritative sources; no example safety facts are provided here. Use the actual review date, not a future date. Review permits as general safety guidance only; current permit rules must never be guessed or served as live facts.
4. If using Wikipedia or Wikivoyage, save a MediaWiki API JSON response with a plain-text `extract`, canonical `fullurl` and `lastrevid` to `data/raw/`. Save the verbatim excerpt separately as UTF-8 text. Check its match to the OSM object and author/history attribution; do not include current weather, prices, hours, road status or permit rules as static advice. Run the importer with `--reviewed` only after that review. Keep the original extract and article history for licence compliance. The importer cannot independently prove revision/extract correspondence or human review.
5. Review the actual source licences and attribution requirements before distribution; the generic `CC BY-SA` marker in a pack is **not** a complete attribution or licence audit. See `LICENCES.md` and `TO_VERIFY.md`.

## Commands

From the repository root, check FTS5 support:

```sh
python3 -c "import sqlite3; c=sqlite3.connect(':memory:'); c.execute('create virtual table t using fts5(x)'); print('FTS5 available')"
```

Expected: `FTS5 available`. If it fails, install a Python distribution built with SQLite FTS5; the scripts cannot build a pack without it. On Windows PowerShell replace `python3` with `py -3` in the commands below.

After completing steps 1–3 above and saving the three **real, reviewed** Shimla inputs with these exact filenames, run:

```sh
python3 data/scripts/import_osm.py --input data/raw/shimla-osm.json --area Shimla --output data/raw/shimla-places.jsonl
python3 data/scripts/build_pack.py --area Shimla --version 0.1-review --places data/raw/shimla-places.jsonl --checked data/raw/shimla-checked.jsonl --notes data/raw/shimla-safety.jsonl --output data/packs/shimla.sqlite
python3 data/scripts/verify_pack.py data/packs/shimla.sqlite
```

The importer reports imported and skipped counts. The build prints counts; the check prints `PASS` only if the automatic checks pass. These commands are **not runnable as written until those real input files and reviews exist**. A `PASS` does not establish full Phase 2 acceptance. For Kullu-Manali and Rishikesh, prepare separate verified inputs and repeat using their exact area labels and separate output filenames.

To add a verified article excerpt, first provide the article response, text file and actual matching OSM URL. The importer needs `--input`, `--excerpt-file`, `--osm-url`, `--source wikivoyage` (or `wikipedia`), `--reviewed` and `--output`; see `python3 data/scripts/import_wikivoyage.py --help`. Pass each resulting JSONL to the builder with `--narratives PATH`. Do not add `--reviewed` without checking it. Multiple `--narratives` options are supported. A build without article excerpts is structurally valid but is not a complete MVP data pack.

For reproducibility, keep the same inputs, narrative argument order, UTC build date, Python and SQLite versions. Output records are sorted; the build date comes from the system UTC clock. Safety freshness is always checked against the current UTC date, so stale notes cannot be made current by choosing an old build date. Exact byte identity across SQLite versions is not guaranteed.

## Known gaps

No real data import, Wikimedia attribution audit, area-boundary verification, 50-place human review, safety review, Android FTS5 compatibility test, map tile build or pack distribution has been done. The app does not yet consume these packs. There is no release acceptance from the synthetic tests.

## Android search prototype (not connected to the app)

`RegionPackReader` is an internal, read-only experiment for the pack schema above. It checks the requested area and `source_format`, accepts a bounded literal-only query, searches FTS5 with bound SQL parameters, and returns at most five untrusted place records or an unavailable/invalid-query result. Search results have **not** passed provenance, review, relevance, freshness, licensing or security checks and are not wired to Chat, Nearby or inference. This is not a pack installer, downloader, authenticated manifest, boundary check, complete schema validation, safety-note freshness gate, offline map or release acceptance. The production travel-generation gate remains closed.

The Python host contract test uses a synthetic database and checks the Android SQL against the builder schema; it does not execute Kotlin or Android. JVM tests check query construction. The Android instrumented tests create a synthetic pack on the device, test read-only lookup and fail-closed behavior for missing FTS, incompatible areas, invalid coordinates and corrupt or missing files. Tests that need FTS5 are **skipped** if the device SQLite lacks FTS5; a skip is not evidence of support. No real-device result is recorded yet.

With the documented Android build prerequisites and an attached device/emulator:

```sh
python3 tools/get_sherpa_runtime.py
cd android
./gradlew --no-daemon --console=plain :app:testDebugUnitTest :app:assembleDebugAndroidTest
./gradlew --no-daemon --console=plain :app:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=org.ghumighumi.app.RegionPackReaderTest
```

Check the test report for skips, and repeat on each supported Android/device class. CI compiles the instrumented test APK but does not run connected-device tests. FTS5 availability is an open compatibility gate: if unavailable, select and test a compatible search engine/build before integrating any pack into user-facing behavior. A safe installer, authenticated metadata, atomic update/rollback, storage controls, provenance/attribution and independent content review are still required.

## Android pack staging prototype (internal only)

`RegionPackInstaller` is a second, **not user-facing** prototype: it streams a caller-supplied candidate to a temporary file in an app-private directory, enforces a 100 MB prototype cap and exact supplied size/SHA-256, calls a required validation callback, rechecks bytes and atomically replaces a fixed area filename. Existing pack data is left untouched on ordinary validation, read or atomic-move failure; cancellation propagates and staged files are removed on normal exit. Installer operations are serialized within this process. No network download, region-pack UI, model inference or search path calls this class.

The caller supplies the expected metadata and validator. **Neither a caller-supplied checksum nor a callback authenticates a pack or proves source provenance, review, safety, licence compliance or SQLite integrity.** There is no trusted catalogue, approved production validator or vetted data yet. `MAX_PACK_BYTES` is a temporary defensive limit, not an estimate of real pack sizes. No fallback copy occurs if atomic replacement is unsupported. Interrupted-process and power-loss recovery, disk-full behavior, cleanup of stages left by process death, directory durability and coordinating open SQLite readers with pack replacement remain unimplemented and must be designed and device-tested before integration.

JVM tests use synthetic byte strings to cover length/hash mismatch, failed validation, validator mutation, IO/atomic-move failures and cancellation. Android instrumented tests use a synthetic SQLite database to exercise the device filesystem and callback; they do not establish content correctness. Run on a connected test device after the prerequisites above:

```sh
cd android
./gradlew --no-daemon --console=plain :app:testDebugUnitTest :app:assembleDebugAndroidTest
./gradlew --no-daemon --console=plain :app:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=org.ghumighumi.app.RegionPackInstallerDeviceTest
```

The device tests have not yet run; host static checks do not execute Kotlin or validate the Android filesystem.

### Android structural validation prototype

`RegionPackStructureValidator` can be passed as the staging installer's validation callback, but is **not wired to a production installer or UI**. Using read-only SQLite and a caller-supplied region, it checks `quick_check`, basic metadata and dates, nonempty places, coordinate ranges, nonempty JSON source arrays, at least 50 distinct referenced review records, the four required topics with review dates within six calendar months, and whether FTS5 can execute a query. It accepts a test clock for reproducible tests; production callers would use the device's UTC clock. Cancellation propagates.

A `VALID` result is strictly a **partial structural result**. It does not authenticate metadata or files, check every source or licence, prove that any reviews occurred, establish truth/boundaries, verify FTS index integrity or relevance, or establish production safety. FTS support is checked by attempting a query; this does not prove all devices support FTS5. Freshness depends on a correct device clock. Continue using the host `verify_pack.py` and independent data, licence and safety reviews; no trust or publication gate has been satisfied. The release travel-generation gate remains off.

Synthetic Android tests exercise invalid areas, coordinates, review counts, stale notes, missing FTS, invalid databases and installer failure preservation. Tests that require FTS5 skip where unavailable; a skip is not a pass. Kotlin date unit tests cover canonical dates and calendar-month boundaries. To run the validator tests on a connected device after setup:

```sh
cd android
./gradlew --no-daemon --console=plain :app:testDebugUnitTest :app:assembleDebugAndroidTest
./gradlew --no-daemon --console=plain :app:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=org.ghumighumi.app.RegionPackStructureValidatorTest
```

These tests have not yet been run on Android. Host tests only exercise extracted SQL with Python SQLite and structural assertions; they do not execute the Kotlin validator.
