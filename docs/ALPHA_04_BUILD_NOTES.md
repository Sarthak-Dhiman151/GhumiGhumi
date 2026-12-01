# GhumiGhumi 0.3.0-alpha.4 — CI test build

**Experimental developer build, not a public production release. Do not rely on it for navigation, travel planning, emergency or medical decisions.**

## Changes since alpha.3

- The optional Hindi voice preview now uses sherpa-onnx with IndicConformer INT8 speech recognition and Piper speech synthesis. The first-start setup offers an in-app, user-initiated download of roughly 205 MB of speech model files. The models are not bundled. Hugging Face, GitHub and CDN providers can receive the device's IP address. More storage is needed for installation.
- Hindi only: English and Hinglish speech are not supported by the selected recognizer/voice. The experience is bounded turn-taking, not full-duplex or uninterrupted speech. Text and speech still use fixed safety responses, not an LLM.
- The experimental local model backend now has single-flight generation and cancellation handling; raw generated content remains blocked. Downloads reject HTML and transformed responses.

## Important limitations

- The model files have not been downloaded or exercised as part of this build. The voice download, extraction, recognition, playback, accessibility, lifecycle and device performance have **not been tested on a physical phone**. CI unit tests use fixtures, not the real voice models.
- No verified regional packs, offline maps, GPS, real travel answers or field trial exist. Emergency keyword recognition is incomplete and state helplines and coordinates are unavailable.
- **Licensing is not cleared for a public or commercial release.** The bundled sherpa-onnx runtime includes GPL components whose exact source and distribution obligations require review. The selected Piper voice's dataset is labelled CC BY-NC-SA 4.0 and is not cleared for commercial use. See `LICENCES.md` and `VOICE.md`. This build has not been promoted to a public GitHub Release.
- The APK is debug-signed and intended only for testing. It targets Android 10+ arm64 but has not been device-tested. Debug signing keys may differ from earlier alphas, preventing updates. **Uninstalling an older version deletes its locally saved pins and settings.**

The Android workflow produces an APK and a SHA-256 file as an Actions artifact after tests pass. The checksum verifies downloaded bytes, not the app's correctness, safety or licence compliance. CI artifacts expire under the workflow's retention policy.
