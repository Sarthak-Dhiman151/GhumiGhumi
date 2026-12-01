> **Current alpha note:** An opt-in debug-only ungrounded text and Hindi voice preview was added after this baseline description. See `ALPHA_CHAT.md` and `MODEL_CATALOG.md` for the current catalogue, service, user-approved exceptions and limitations. The guarded production travel path and release gates remain closed. The older baseline below is historical where it says no UI model integration exists.

# Android architecture

## Current implementation

This is an early, single-activity Kotlin/Compose application, **not a finished guide**. The model is trained elsewhere. No model URL is configured, no real data pack is installed, and no model download or inference has been tested on a phone. The debug APK and Kotlin unit tests built on GitHub Actions at commit `6e76c23`; this includes the online map and saved pins but has not been device-tested.

```text
MainActivity / Compose
 ├─ ModelSetupScreen ──> WorkManager ──> ModelDownloadWorker
 │                            │              └─ private files/models/<sha256>.gguf
 │                            └─ resumable HTTP(S), progress and foreground notification
 ├─ ChatScreen ──> ChatRouter ──> fixed emergency / check-online / no-data response
 │     └─ VoiceCoordinator ──> opt-in sherpa-onnx Hindi ASR + Piper TTS (preview only)
 ├─ Map ──> opt-in MapLibre Native + OpenFreeMap online preview
 ├─ Nearby / Safety / Settings ──> unavailable states, dialer, language/theme settings
 └─ Debug only: BenchmarkScreen ──> BenchmarkService ──> llama.cpp JNI benchmark
```

`ModelConfig` reads public build metadata from `local.properties`. The starting screen offers a single in-app download button, showing the expected size and network notice. The worker accepts an immutable Hugging Face HTTPS URL, limits redirects to Hugging Face domains, attempts byte-range resume, and verifies size, GGUF magic and a developer-supplied SHA-256 before moving the file into private app storage. WorkManager schedules the work across app recreation and uses a foreground notification. The checksum establishes consistency with the developer's metadata, not model safety or correctness. Exact HTTP/CDN and Android background behavior still require device testing.

The user requested voice despite the original MVP exclusion. A bounded, opt-in Hindi voice preview uses downloaded IndicConformer INT8 and Piper models through sherpa-onnx, and only speaks fixed responses. Model downloads and Android speech behavior have not been tested on a phone. It stops on lifecycle exit; it is not uninterrupted or model-backed. See `VOICE.md`.

The current chat router **does not call the model**. It prioritizes some multilingual emergency keywords, returns a fixed offline emergency message for those, refuses live-fact questions, and says it does not know for everything else. Keyword detection is incomplete and is not a substitute for the full safety and emergency requirements. The Material 3 UI uses localized English, Hindi and Hinglish resources, persists language/theme choices, offers an emergency dialer shortcut and stores only an anonymous feedback count. It identifies this as an unfinished build and does not show invented places, helplines, live status or safety notes. The model file has no chat integration yet. This conservative fallback is not a passed FR-1–FR-11 implementation.

The map screen only creates MapLibre after the user chooses to load the online OpenFreeMap preview. Its camera starts at a world overview, with no GPS sent by the app; the provider and its resources can see the viewed areas and IP address. Visible attribution and a close control are provided. Users can add, view and delete locally saved, user-labelled pins; the pin list is accessible without a network and is not a set of verified places. Offline tiles, map downloads and location dot remain unimplemented and must not be inferred from the online map.

The JNI library now also has an experimental warm `LocalSession` with embedded-template formatting, strict 1,024/120 token limits and cancellation. An unexported foreground service rechecks model integrity and hosts the session on a worker thread. `InferencePolicy` prioritizes emergency/live-fact bypass and missing evidence, but travel generation is hard-disabled and raw output is discarded; no app chat calls this service. See `LLM_DEPLOYMENT.md` for the unpassed gates and model configuration.

The original native bridge is a developer benchmark only: its prompt is hard-coded and it copies a user-selected model temporarily. It does not provide session reuse, general prompts, token cancellation, or travel answers. It remains accessible only through a debug-build settings action. It performs inference in a foreground service on an IO dispatcher.

## Target boundaries, not yet implemented

- **UI / ViewModels:** five screens, shared state, explicit loading/error/empty states, translations and accessible navigation. Persist only non-sensitive settings; answer feedback contains no personal data.
- **Packs:** user-approved Wi-Fi download, authenticated metadata, resumable transfer, checksum and atomic install/delete of one SQLite database and map tiles per region. Display version and size; retain existing pack on failure.
- **Retrieval:** local SQLite FTS5 plus last-fix distance filter, at most five rows and a tested relevance threshold; empty results must prevent unsupported answers. Android FTS5 support and the pack schema require real-device testing.
- **Router:** one decision point for emergency bypass, connectivity, freshness, local and live/cache paths, source labels, caution and no-guess rules. Emergency cards need verified state helplines and coordinates; fixed current fallback is incomplete.
- **Inference:** experimental service-owned llama.cpp session and native token limits exist, but it is not connected to chat. Validate model output and enforce all safety rules before ever releasing generated responses.
- **Location/maps/live:** add a privacy-preserving last GPS fix, MapLibre offline tiles and location dot; timestamped weather cache; explicit opt-in before any cloud fallback transmits text. Only the opt-in online map preview currently exists.

Internet must never be required for installed offline capabilities. Do not send questions or GPS to model downloads or weather; cloud fallback requires informed opt-in. All verified safety notes must be current and attributed, and the model/OSM/Wikimedia licences must be audited before release.

## Verification and release

`tests/` exercises synthetic data and Python structural checks. Kotlin unit tests covering router, chat state, configuration and pin validation passed in GitHub Actions for commit `6e76c23`; the local sandbox cannot build Android. WorkManager and CDN behavior, airplane-mode flows, real-phone inference/performance, independent held-out evaluation and the 10-person field trial are all outstanding. See `TO_VERIFY.md`, `RUNTIME_DECISION.md`, and the original requirement PDFs. Passing an individual test does not satisfy the release gate.
