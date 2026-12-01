# Sources and licences

This is an initial inventory, not a completed release audit. The listed travel data has not been downloaded or redistributed yet.

| Source | Licence or terms | Status and release work |
| --- | --- | --- |
| [llama.cpp](https://github.com/ggml-org/llama.cpp), commit `2881150433e320c3167fd54745d37b993863da2c` | MIT; copyright 2023–2026 ggml authors | Pinned source, compiled into the benchmark. The licence text is included in `android/app/src/main/assets/licenses/llama.cpp-LICENSE.txt`. Check dependencies and distribution obligations before release. |
| [Gemma 3](https://ai.google.dev/gemma/docs/core/model_card_3) / [Gemma terms](https://ai.google.dev/gemma/terms) | Gemma Terms of Use, including use restrictions; not an Apache or MIT model licence | Candidate only, not distributed here. Review the current terms and prohibited-use policy for the exact model and intended use; satisfy notices, licence copies, modifications and downstream use restrictions before distribution. Release compatibility is **not yet confirmed**. |
| [ggml-org Gemma 3 1B IT QAT GGUF](https://huggingface.co/ggml-org/gemma-3-1b-it-qat-GGUF) | Gemma model terms and repository-specific notices | Candidate Q4_0 test file; verify exact revision, provenance, integrity and applicable terms before use/distribution. No weights are included. |
| [llama-cpp-python](https://github.com/abetlen/llama-cpp-python) | MIT | Optional local evaluation adapter; review its bundled dependencies and licence obligations before distribution. |
| OpenStreetMap | ODbL | Planned data source; track individual extracts and required attribution, database notices and share-alike obligations before distribution. |
| Wikivoyage | CC BY-SA | Planned data source; retain article URLs, author/attribution and applicable licence version and share-alike notices before distribution. |
| Wikipedia extracts | CC BY-SA | Planned data source; retain article URLs, author/attribution and applicable licence version and share-alike notices before distribution. |
| Hand-written safety notes | Project-owned, subject to review | None created yet; record authorship and review dates. |

The benchmark includes no OSM or Wikimedia data. Dependency licences, model suitability, third-party model-file provenance, attribution display and all distribution obligations still require a release audit.

## Online map preview

- [MapLibre Native 11.11.0](https://github.com/maplibre/maplibre-native) is BSD-2-Clause. Its copyright and licence notice is bundled in `android/app/src/main/assets/licenses/maplibre-native-LICENSE.txt`. Review transitive dependencies and all notices before distributing.
- [OpenFreeMap](https://openfreemap.org/quick_start/) serves an OSM-derived vector map; the preview visibly credits OpenFreeMap, OpenMapTiles and OpenStreetMap contributors. OpenStreetMap data is ODbL; check complete attribution and share-alike obligations for all distributed data and styles.
- [OpenFreeMap terms](https://openfreemap.org/tos/) as of 2026-11-28 allow mobile offline downloads only with at most 3,000 tiles and 50 MB per user-started download, at most four parallel requests, and a unique app User-Agent. No offline download is implemented. Check current terms before adding downloads or shipping; public service is provided without an availability guarantee.
- The [provider privacy policy](https://openfreemap.org/privacy/) explains logging, error logs, and possible Cloudflare processing. Online map requests reveal the viewed map area and IP address to the service; the app asks before making them and does not supply a GPS position.

## UI design reference

The UI was informed by the independent [Material 3 Expressive design skill](https://github.com/abhixv/google-m3-expressive-design-skill), commit `797764c24eb5f96d601f022bb9d3c8167140af7f`, by abhixv (MIT for its original work). Its Material Design guideline summaries are derived from Google LLC's Material Design documentation, licensed CC BY 4.0, and AndroidX token references come from Android Open Source Project sources under Apache 2.0; see the skill's [NOTICE](https://github.com/abhixv/google-m3-expressive-design-skill/blob/797764c24eb5f96d601f022bb9d3c8167140af7f/NOTICE.md). No reference images or skill source files are bundled in the app. Material Design is a Google trademark; this project is not endorsed by Google.

## Experimental sherpa voice runtime and model

- [sherpa-onnx 1.13.8](https://github.com/k2-fsa/sherpa-onnx/tree/v1.13.8) is Apache-2.0; its upstream Android static runtime may include ONNX Runtime and **eSpeak NG (GPL-3.0-or-later)** and other third-party components. The sherpa and eSpeak licence texts are included in app assets, but that alone does not satisfy all GPL source, notice, licence-compatibility and distribution duties. Review the exact binary's corresponding source and transitive notices before distributing any APK with this runtime.
- The [IndicConformer Hindi conversion](https://huggingface.co/daxpatel235/sherpa-onnx-indicconformer-hi-ctc-int8) is listed as MIT, with credit to AI4Bharat and the converter; verify provenance and redistribution rights.
- The [Piper pratham Hindi model card](https://huggingface.co/rhasspy/piper-voices/blob/main/hi/hi_IN/pratham/medium/MODEL_CARD) labels the training dataset CC BY-NC-SA 4.0. The voice preview is not cleared for commercial use. Verify model and dataset rights independently; use an appropriately licensed voice or obtain rights before a commercial release.

### Source provenance for the experimental runtime

The pinned AAR is `sherpa-onnx-static-link-onnxruntime-1.13.8.aar` (SHA-256 `b22c3fc1b6a45666d28892bb2f7694beeb77a8362d7ebd77c1a5431ec9435471`). The upstream [sherpa-onnx v1.13.8 source and build scripts](https://github.com/k2-fsa/sherpa-onnx/tree/v1.13.8) pin their [eSpeak NG source at `ed530aa113046142eb5115cf2fc9157854d0ffe1`](https://github.com/csukuangfj/espeak-ng/tree/ed530aa113046142eb5115cf2fc9157854d0ffe1) and [piper-phonemize at `f3ff95afc03640bc1399e113e83361192a2fafb4`](https://github.com/csukuangfj/piper-phonemize/tree/f3ff95afc03640bc1399e113e83361192a2fafb4). These links aid review; they are **not** a verified complete corresponding-source offer or proof of licence compliance for the supplied binary. Confirm the exact binary's complete source, scripts, notices and compatibility with the app's own licensing before distribution. The project currently has no root licence file.
