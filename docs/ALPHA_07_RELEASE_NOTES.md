# GhumiGhumi 0.3.0-alpha.7 — debug preview

**Experimental alpha, not a validated travel guide, navigation system or hands-free driving system.** Do not rely on model responses or this app for travel, road, weather, medical or emergency decisions. Emergency and current-information keyword checks are incomplete.

## What's new

- Status-bar/cutout insets, a collapsible sidebar, light and dark themes, and chat layout changes including translated examples and a status strip. A 60 Hz display request is best-effort, not a frame-rate guarantee.
- An SOS button opens a model-free 112 dialer shortcut. State helplines and live coordinates are **not available**; the dialer requires phone service. This is not an emergency service.
- Experimental chat is opt-in, debug-only, ungrounded and unverified. Voice is an optional Hindi-only preview, using separate model downloads and microphone permission. Reviewed regional packs, region-pack downloads and offline map tiles are not available. The pack button opens the unavailable-packs section in Settings.
- Model, voice and map downloads require a network connection and explicit user action. The optional online map is consented; saved map pins are local.

## Installation and testing

The APK is **debug-signed**, targets Android 10+ on arm64 and reports version `0.3.0-alpha07` (version code 8). A different debug signing key may prevent an upgrade; uninstalling deletes local settings and saved pins. The accompanying SHA-256 file verifies download integrity, not safety or licence compliance.

A passing CI build is not proof of real-device accessibility, notch/large-font rendering, inference, voice, downloads, performance or safety. These require independent device testing. The APK includes no model or voice weights.

## Licensing status

The sherpa-onnx static runtime includes third-party components whose complete corresponding source, transitive notices and compatibility with the app's own licensing remain unverified. The optional Piper voice training dataset is marked CC BY-NC-SA 4.0 and is not cleared for commercial use. This prerelease does **not** assert that distribution obligations have been satisfied. See [licence inventory](https://github.com/Sarthak-Dhiman151/GhumiGhumi/blob/v0.3.0-alpha.7/docs/LICENCES.md) and [voice notes](https://github.com/Sarthak-Dhiman151/GhumiGhumi/blob/v0.3.0-alpha.7/docs/VOICE.md).
