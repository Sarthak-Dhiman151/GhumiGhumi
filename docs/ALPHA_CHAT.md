# Experimental local text and voice chat

**Debug-build preview only. Not a travel guide, navigation aid, medical adviser, emergency service, or safety-tested release.** The user approved an alpha-only exception for ungrounded generated text and voice. The original SRS and all release blockers remain unchanged. The normal grounded travel-generation gate remains closed.

## Try it

1. On first start or in **Settings → Models & packs**, download and select a model. See `MODEL_CATALOG.md` for model sizes and licensing. Downloads use data and are not bundled.
2. Open **Chat**, select **Enable experimental chat**, read the warning, and confirm. The selected model is loaded locally for each response, so startup can be slow. Enter a question and tap **Send**. Output is streamed and labelled as an unverified on-device model response. **Stop generation** cancels; model loading may not stop immediately.
3. For voice, tap the microphone in the Chat composer, download the optional Hindi voice assets if needed, and grant microphone permission. The interface language can be English, Hindi or Hinglish. Speech recognition is Hindi-only, not English or Hinglish; the Piper voice reads the same unverified generated reply after it finishes. It is turn-taking, not full-duplex. Stop, leave chat or background the app to end the session; the existing limits are 8 turns, three minutes and repeated silence.

The opt-in lasts for the visible chat session; questions and replies stay in memory, not in Android intents or a network service. The private, non-exported foreground service verifies the selected file before each load, holds the shared model-file lease during inference, and disposes it after each turn. It cannot guarantee hardware compatibility or performance. The GGUF chat template and small bounded conversation history are used; model output can still be wrong, unsafe, misleading, or in the wrong language. Prompt instructions and keyword filtering are not safety validation.

Emergency and live-information keyword bypasses are retained before model calls, including 112 for detected emergencies; **keyword detection is incomplete** and must not be relied on. No evidence retrieval, factual validation, GPS or authoritative live data is connected to the experimental preview. There are no verified region packs or held-out model evaluations. Inference, streaming, stop, cancellation, memory, microphone, recognition and playback have not been tested on a real phone or with the actual models. Do not claim they work until such tests are completed. Review `LICENCES.md` and `VOICE.md` before distributing any APK; the GPL runtime obligations and Piper voice dataset licence remain unresolved.

## Chat usability and troubleshooting

The persistent composer provides send, stop and voice controls; the status area links to model and voice settings. A model selection change now updates Chat immediately. The app reports missing or invalid files, changed selection, known model-load/template/context failures, memory errors and a generic fallback without displaying raw native errors. A successful build or compatibility check does not prove that downloads, generation, voice recognition or playback work on a phone. These paths still need real-device testing, including microphone permission and interrupted downloads.

## First-run introduction

New installations see a skippable four-page introduction before the optional in-app model and voice setup. It describes on-device alpha chat, its safety limits and the network requests made by downloads and the optional online map. Skipping the introduction still opens model setup; users may continue without downloading and revisit Settings. Existing installations that have already completed setup do not see the introduction again. The introduction does not grant consent for experimental chat or start any download; those actions still require separate user choices. Visual layout and navigation need testing on real devices, including large text and screen readers.

## Voice-first home and navigation

The empty chat screen has a large Hindi voice entry and a text composer. The warning card opens the existing consent dialog and links to the packs section in Settings; packs cannot yet be downloaded. Model and voice setup remain in Settings. The status strip reports Android’s validated-network state, no installed pack, and the selected model and quantization (not a verified device capability). Example prompts only fill the composer. A voice animation appears only during active listening. The SOS control opens a model-free 112 dialer card; state helplines and coordinates are unavailable in this build. A collapsible navigation drawer provides Chat, Nearby, Map, Safety and Settings; use the menu button to open it and the close button, back action or outside tap to dismiss it. The home screen tells users to park safely before interacting: this preview is not a validated hands-free driving system. Voice, accessibility, navigation, keyboard and large-text layouts still require real-device testing.

## Display and performance investigation

The UI uses Android density-independent dimensions and scalable text; it does not force a display resolution or refresh rate. Secondary text and labels use a smaller Material-scale hierarchy while keeping body text and controls legible. The preview batches generated-text UI updates to at most one per 80 ms after the first chunk and always flushes the last cumulative text, including on cancellation. The online map updates its saved markers only when the map or pin list changes, rather than on unrelated recompositions. These are code-level changes, not measured FPS or latency improvements. Test resolution, display scaling, motion, scrolling, keyboard and text size across real devices and both themes, and profile frame times and model inference on a physical phone before claiming a performance target.

### Display refresh request

While the main activity is resumed, the app requests a supported refresh rate close to 60 Hz at the display's current physical resolution; if none is available it leaves the choice to Android. The hint is removed when the activity is paused. Android, power-saving settings and device hardware may ignore or alter this preference. Display refresh is not the same as rendered FPS: smooth 60 FPS during chat, maps, inference and voice is not guaranteed or measured. Profile a release-like build on real devices, and measure frame times separately from model tokens per second.
