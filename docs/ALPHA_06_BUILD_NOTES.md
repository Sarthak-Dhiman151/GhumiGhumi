# GhumiGhumi 0.3.0-alpha.6 — CI test build

**Debug alpha only. Not a production release or a validated hands-free driving system.** Do not rely on this preview for navigation, travel, road, weather, medical or emergency decisions.

## What's included

- Voice-first chat home with a prominent Hindi microphone entry, persistent text composer and a navigation drawer. Safety remains directly accessible from the top bar. The screen asks drivers to park safely before interacting.
- Skippable onboarding, optional in-app model and voice setup, experimental chat consent, model status and source labels. Experimental model answers are ungrounded and unverified. Emergency and live-information keyword checks are incomplete.
- Model selection and integrity checks, optional Hindi IndicConformer/Piper voice, consented online map preview and local user-saved pins. No model or voice weights, reviewed regional packs or offline map tiles are bundled.

## Limitations and distribution

- The build targets Android 10+ arm64. The in-app version is `0.3.0-alpha06` (version code 7); the debug signing key may differ from older builds. Uninstalling an older app deletes its local settings and saved pins.
- No actual model inference, download, voice recognition or playback, driver-safety, performance, accessibility or real-device field tests have been established by CI. A successful build is not proof these features work. See `ALPHA_CHAT.md`, `VOICE.md` and `TO_VERIFY.md`.
- **Public distribution is not cleared.** The bundled sherpa-onnx runtime includes components with unresolved corresponding-source, notice and licence obligations. The optional Piper voice's dataset is marked non-commercial; review its rights for the intended use. See `LICENCES.md` and `VOICE.md` before distributing an APK. This test build is not a public GitHub Release.
- The Android CI workflow provides a debug APK and SHA-256 file as an Actions artifact after checks pass. Its checksum verifies matching bytes, not safety or licence compliance; the artifact expires under the workflow's retention policy.
