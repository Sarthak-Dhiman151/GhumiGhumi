# Sources and licences

This is an initial inventory, not a completed release audit. The listed travel data has not been downloaded or redistributed yet.

| Source | Licence or terms | Status and release work |
| --- | --- | --- |
| [llama.cpp](https://github.com/ggml-org/llama.cpp), commit `2881150433e320c3167fd54745d37b993863da2c` | MIT; copyright 2023–2026 ggml authors | Pinned source, compiled into the benchmark. The licence text is included in `android/app/src/main/assets/licenses/llama.cpp-LICENSE.txt`. Check dependencies and distribution obligations before release. |
| [Gemma 3](https://ai.google.dev/gemma/docs/core/model_card_3) / [Gemma terms](https://ai.google.dev/gemma/terms) | Gemma Terms of Use, including use restrictions; not an Apache or MIT model licence | Candidate only, not distributed here. Review the current terms and prohibited-use policy for the exact model and intended use; satisfy notices, licence copies, modifications and downstream use restrictions before distribution. Release compatibility is **not yet confirmed**. |
| [ggml-org Gemma 3 1B IT QAT GGUF](https://huggingface.co/ggml-org/gemma-3-1b-it-qat-GGUF) | Gemma model terms and repository-specific notices | Candidate Q4_0 test file; verify exact revision, provenance, integrity and applicable terms before use/distribution. No weights are included. |
| [llama-cpp-python](https://github.com/abetlen/llama-cpp-python) | MIT | Optional local evaluation adapter; review its bundled dependencies and licence obligations before distribution. |
| [Unsloth](https://github.com/unslothai/unsloth) | Apache-2.0 core; optional Studio components AGPL-3.0 | Planned training dependency. Audit the exact installed version, components and dependencies before release. |
| [Unsloth Gemma 3 1B IT QAT](https://huggingface.co/unsloth/gemma-3-1b-it-qat) | Gemma Terms of Use | Notebook candidate only; verify access, upstream lineage, terms and export compatibility. No weights are included. |
| OpenStreetMap | ODbL | Planned data source; track individual extracts and required attribution, database notices and share-alike obligations before distribution. |
| Wikivoyage | CC BY-SA | Planned data source; retain article URLs, author/attribution and applicable licence version and share-alike notices before distribution. |
| Wikipedia extracts | CC BY-SA | Planned data source; retain article URLs, author/attribution and applicable licence version and share-alike notices before distribution. |
| Hand-written safety notes | Project-owned, subject to review | None created yet; record authorship and review dates. |

The benchmark includes no OSM or Wikimedia data. Dependency licences, model suitability, third-party model-file provenance, attribution display and all distribution obligations still require a release audit.
