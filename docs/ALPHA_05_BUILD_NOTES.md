# GhumiGhumi 0.3.0-alpha.5 — CI test build

**Experimental debug build, not a production release. Do not rely on it for navigation, travel planning, emergency or medical decisions.**

## Changes since alpha.4

- A PocketPal-inspired settings bar separates Models & packs, App, and Privacy & about. It is accessible from the top bar or the existing adaptive navigation.
- For the single model configured by the developer, settings show the pinned filename, size and checksum, download status, and an explicit file-integrity check. Setup supports cancelling a download and checking or repairing a present model. Confirmed removal is restricted to the configured GGUF and its partial download; it leaves voice files, saved pins and other model versions alone.
- Language and theme remain persisted settings. The optional Hindi voice download and unavailable regional packs are grouped with model management. There is no model catalogue, arbitrary import, or generation tuning.

## Important limitations

- A matching size, GGUF header and SHA-256 confirm file integrity against the configured metadata, not the model's safety or suitability. Travel generation remains hard-disabled; the app uses fixed fallback responses. If model metadata has not been supplied to the build, model download is unavailable. No language model is bundled.
- The Hindi-only IndicConformer INT8 / Piper voice preview requires an optional, user-initiated in-app download of roughly 205 MB, plus installation space. Hugging Face, GitHub and CDN providers can receive the device's IP address. No voice model weights are bundled.
- The model and voice features, settings accessibility, download/removal lifecycle and performance have **not been tested on a physical phone** with the real model files. No verified regional packs, offline maps, GPS, real travel answers or field trial exist. Emergency keyword recognition is incomplete; state helplines and coordinates are unavailable.
- **Licensing is not cleared for a public or commercial release.** The bundled sherpa-onnx runtime includes GPL components whose exact source and distribution obligations require review. The selected Piper voice's dataset is labelled CC BY-NC-SA 4.0 and is not cleared for commercial use. See `LICENCES.md` and `VOICE.md`. This test build has not been promoted to a public GitHub Release.
- The APK is debug-signed and intended only for testing on Android 10+ arm64. Debug signing keys may differ from earlier builds, preventing an update. **Uninstalling an older version deletes its locally saved pins and settings.**

The Android workflow produces an APK and a SHA-256 file as an Actions artifact after tests pass. The checksum verifies downloaded bytes, not the app's correctness, safety or licence compliance. CI artifacts expire under the workflow's retention policy.
