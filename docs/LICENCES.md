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

### Alpha.6 runtime provenance review (partial; not release clearance)

The `v1.13.8` tag resolves to sherpa-onnx commit [`11afbd009a7f8c08f4bcf2fc1b265d0df4670fbf`](https://github.com/k2-fsa/sherpa-onnx/tree/11afbd009a7f8c08f4bcf2fc1b265d0df4670fbf). The upstream [release asset metadata](https://github.com/k2-fsa/sherpa-onnx/releases/tag/v1.13.8) gives the same SHA-256 and 38,691,998-byte size as our pinned static AAR. The upstream [successful tag build](https://github.com/k2-fsa/sherpa-onnx/actions/runs/34486043621) includes the Android static-library and AAR jobs. Its [workflow](https://github.com/k2-fsa/sherpa-onnx/blob/11afbd009a7f8c08f4bcf2fc1b265d0df4670fbf/.github/workflows/android-static.yaml) describes building JNI libraries with `BUILD_SHARED_LIBS=OFF` and packaging them in an AAR. This is provenance evidence, not an independently reproduced byte-for-byte build.

The [arm64 build script](https://github.com/k2-fsa/sherpa-onnx/blob/11afbd009a7f8c08f4bcf2fc1b265d0df4670fbf/build-android-arm64-v8a.sh) defaults TTS to ON, sets Android NDK from the build environment, and defaults ONNX Runtime to 1.28.2. For static linkage it downloads a separate prebuilt [`onnxruntime-android-arm64-v8a-static_lib-1.28.2.zip`](https://github.com/csukuangfj/onnxruntime-libs/releases/tag/v1.28.2); GitHub's asset metadata reports size 229,052,542 and SHA-256 `bc68410f35f13df82c260830bf476ee5565f5efd0ec7622297829a929613c6c0`. The binary was not downloaded or inspected in this review. The tag's CMake files pin the eSpeak NG and Piper phonemizer sources listed above, and enabling TTS includes those dependencies.

**Still open:** establish the exact source, patches, build scripts, licences and notices for the separately prebuilt ONNX Runtime and its transitive dependencies; confirm the full corresponding source and toolchain/flags for the actual shipped AAR, any required installation information and notices, and the compatibility and distribution terms of the complete APK. Confirm provenance and distribution rights for separately downloaded models. These findings do not establish legal compliance, and linking upstream repositories or labelling a release experimental does not by itself close these items. Obtain an appropriate independent licence review before public distribution.
