# GhumiGhumi 0.3.0-alpha.2 — map and backend preview

**Developer preview only. Do not use this app for navigation, emergency decisions, medical advice or travel planning.** This is not a finished or safety-tested travel guide.

## What's new since alpha.1

- An opt-in online map using MapLibre and OpenFreeMap, with attribution and a privacy notice. Opening the map sends your IP address and viewed areas to the provider; it does not use device GPS.
- User-labelled map pins stored on the device, with an offline pin list. These are user-added coordinates, not verified places.
- An experimental on-device llama.cpp session and foreground-service backend with model integrity, context-size and cancellation safeguards. **Travel generation is disabled and not connected to chat.**
- Optional build-time configuration for a public Hugging Face GGUF. No model weights are included; download requires valid publisher-provided URL, checksum and size.

## Known limitations

- Offline map tiles, region packs, GPS and Nearby results, verified retrieval, live weather and cloud fallback are not available.
- Chat gives fixed safety-first responses and cannot answer travel questions. Emergency keyword detection is incomplete; state helplines and coordinates are unavailable. Do not rely on this alpha in an emergency.
- No real model inference, phone performance, safety evaluation or field trial has been completed. Download and map behavior have not been verified on a physical phone.
- This APK is **debug-signed**, targets Android 10+ arm64 and is for testing only. It is not a production or Google Play release. It may not update alpha.1 because debug signing keys can differ. **Uninstalling the old app deletes its locally stored pins and settings**; do not uninstall if you need that data.
- Map usage is subject to OpenFreeMap and OpenStreetMap terms and attribution. Offline map downloads are not implemented.

The attached SHA-256 file can be used to check the APK matches the published artifact; it does not certify safety. See the repository README, `docs/ARCHITECTURE.md` and `docs/LLM_DEPLOYMENT.md` for details.
