# GhumiGhumi 0.3.0-alpha.3 — Material UI and voice preview

**Developer preview only. Do not use this app for navigation, emergency decisions, medical advice or travel planning.** This is an unfinished, unverified travel guide.

## What's new since alpha.2

- Refreshed Material 3 interface with a mountain illustration, tonal cards, updated light/dark colors and adaptive navigation for wider screens. Illustrations are not maps or real-time conditions.
- Optional bounded, turn-by-turn voice preview using Android's on-device recognizer and a system TTS voice reported as offline. It speaks only the same fixed safety-first responses as text chat. It requires Android 12 or newer and compatible installed device speech services; their availability, accuracy and provider privacy behavior vary. It stops when you leave chat, after eight turns, after repeated silence or after three minutes. This is **not** uninterrupted or model-backed voice chat.
- Documentation now lists the remaining requirements and release gates in `docs/RELEASE_ROADMAP.md`. Obsolete training-data generation scaffolding has been removed; app and evaluation foundations are retained.

## Existing features and important limitations

- The opt-in OpenFreeMap online map discloses your IP address and viewed areas to its providers. It does not use GPS. Saved pins are user-labelled and stored on-device; they are not verified places. Offline map tiles and region packs do not exist in this build.
- Chat gives fixed safety-first responses and cannot answer travel questions; emergency keyword detection is incomplete, and state helplines and coordinates are unavailable. Never rely on this alpha in an emergency.
- No model weights are bundled. Model downloading requires valid public build configuration, and even an installed model is **not connected to chat**. Real retrieval, Nearby results, location, live weather and cloud fallback are not implemented.
- No real-phone installation, usability, accessibility, voice privacy, inference, performance, 150-question evaluation or field trial has been completed. Language support depends on the device speech services.
- This APK is **debug-signed**, targets Android 10+ arm64 and is for testing only; voice preview requires Android 12+. It is not a production or Google Play release. It may not update alpha.1 or alpha.2 because debug signing keys can differ. **Uninstalling an older app deletes locally saved pins and settings.** Do not uninstall if you need that data.

The attached SHA-256 file checks that the APK matches the published artifact; it does not certify safety. See the README, `docs/VOICE.md` and `docs/RELEASE_ROADMAP.md` for details.
