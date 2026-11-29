# GhumiGhumi 0.3.0-alpha.1 — interface preview

**Developer preview only. Do not use this app for navigation, emergency decisions, medical advice or travel planning.** This is an incomplete alpha, not the MVP or a safety-tested release.

## What is included

- Material 3 single-activity interface with Chat, Nearby, Map, Safety and Settings screens.
- English, Hindi and Hinglish interface options; light, dark and system appearance.
- Fixed offline safety-first chat responses, a 112 dialer shortcut and a local anonymous unhelpful-feedback count.
- In-app model download mechanism, which is **not configured** in this build because the model has not yet been published.
- A debug-only llama.cpp benchmark for developers.

## Important limitations

- No model is bundled, downloaded or connected to chat. Chat cannot answer travel questions; keyword recognition is incomplete and cannot be relied upon to detect emergencies.
- Real region packs, retrieval, Nearby results, offline maps, weather, cloud fallback, state helplines and GPS coordinates are not implemented or available in this build.
- No real safety notes, model evaluation, phone-performance measurements, device acceptance tests or field trials have passed. The illustrations are not maps.
- The APK is **debug-signed**, intended for developer testing only. It is not suitable for Google Play or production distribution; future builds may not update this APK because debug keys can differ.
- Android 10+ arm64 is targeted, but this build has not been installed or tested on a physical device. No model URL, user credentials, API keys or private data are included.

The attached SHA-256 file allows you to check that the APK you downloaded matches the published artifact; it does not certify the app's safety. See the repository README and `docs/ARCHITECTURE.md` for current status.
