# Roadmap to a fully functional, professional release

This is a working checklist, not proof that any gate has passed. The authoritative requirements and exact acceptance conditions remain `MVP_SPEC.pdf`, `PRD.pdf` and `SRS.pdf` (especially SRS section 7). Voice was explicitly requested later and is an additional feature, not a replacement for the original requirements. No production model, reviewed regional packs, real-phone performance measurements, held-out evaluation results or field trial exist yet.

## Current state

The app has a Compose interface, a configurable in-app model downloader, an experimental local inference service whose travel-output gate is **closed**, a conservative fixed-response chat router, optional bounded voice preview, a consented online map with local user pins, an emergency dialer shortcut and language/theme settings. Host tests and Android debug builds run in CI. These are foundations and previews, not a complete offline travel guide. No new UI design makes unavailable data or features available.

## 1. Model and device foundation

- [ ] Produce externally and verify the intended 1B, 4-bit GGUF, maximum 800 MB, model/chat-template compatibility, intended use, origin, training provenance and distribution licence (DR-4, DR-5, DR-6, DR-8). The user owns training externally; do not add training data or secrets to this repository.
- [ ] Publish an immutable public Hugging Face revision; obtain its exact file URL, byte count and SHA-256, configure the build as described in `LLM_DEPLOYMENT.md`, and test the one-tap in-app download, trusted redirects, retries, range resume, cancellation, integrity failure, storage exhaustion, notification permission, reboot and app update on devices. Secure release configuration and avoid exposing private credentials.
- [ ] Test actual JNI model load, tokenizer and chat template, multilingual output, UTF-8 streaming, foreground-service lifecycle, error handling, cancellation and resource cleanup. Ensure first token **under 3 seconds**, at least **8 tokens/s**, under **2.5 GB RAM**, and no crash during **30 minutes** of chat on the specified real 6 GB phone; also test the lower-end phone required by SRS section 7. Record actual results and measurement method (NFR-1, NFR-2). The existing benchmark is not acceptance evidence.

## 2. Trustworthy offline data and packs

- [ ] Obtain properly licensed, current source extracts and verify region boundaries, source provenance and attribution; manually check at least **50 key places per region**, including real names, categories, coordinates, districts and update dates (DR-2, DR-3).
- [ ] Create and independently review dated local notes for altitude, night driving, monsoon and permits; obtain reviewed Hindi and Hinglish translations and implement a release-build failure for notes older than six months. Verify official state helplines and never invent them (FR-11, FR-14, NFR-5).
- [ ] Build and verify actual versioned SQLite/FTS5 databases with `place`, `place_fts`, `safety_note` and `live_cache` (DR-1). Verify FTS support on target Android devices, integrity, upgrades, attribution and source traceability; synthetic fixtures are not real packs.
- [ ] Implement secure pack metadata and distribution, Wi-Fi download, progress, pause/resume, checksums, atomic install/update, size/version display and deletion. Preserve an existing installed pack if a download is interrupted or invalid; verify offline/no-storage and corrupt-file behavior (FR-15, FR-16, NFR-8).
- [ ] Supply licensed offline map tiles per region and enforce the chosen provider’s current offline-download terms, attribution and user-agent requirements. Test MapLibre rendering without connectivity (FR-13). Current OpenFreeMap preview is online only.

## 3. Complete the travel experience

- [ ] Implement permission rationale and privacy-preserving last GPS fix with location provider, no-fix and stale-fix states; build the nearest-ten places by category and distance from verified packs. Display the user’s location on the offline map and verified coordinates on the emergency card (FR-11–FR-13).
- [ ] Implement local FTS5 retrieval with last-fix distance filtering, up to five relevant results and a tested threshold. Gate no-evidence questions to an honest “I don't know”; maintain source provenance, relevance and freshness (FR-5, FR-6).
- [ ] Build the complete single router for emergency bypass, connectivity, freshness, live/cache/offline choice and current road status, hours, prices and permit rules. Do not guess when fresh trusted data is missing; add verified state helplines and the local-time/location context only when appropriate (FR-7–FR-11).
- [ ] Implement a weather provider, timestamped cache, cache age display and network-failure behavior; choose provider, confirm its privacy, quotas, pricing and licence. If implementing the optional cloud fallback, require informed opt-in before sending text, label live answers and never send GPS without an explicit privacy design (FR-17, FR-18; NFR-9).
- [ ] After the above gates pass, connect the service to chat with validated, bounded prompts; check tool-call schemas and discard invalid output; enforce the 120-token limit, streaming, Stop, language matching and truthful source labels/age. Validate generated output and guard against prompt injection and unsupported facts. Keep the travel-output gate closed until independently verified (FR-1–FR-4, DR-8).
- [ ] Complete the safety card within two taps and reviewed-note dates, check accessibility and offline attribution, maintain local-only non-personal answer feedback, and test all five screens in English, Hindi and Hinglish (FR-14, FR-19–FR-21; NFR-6, NFR-10–NFR-12).

## 4. Voice requested after the original MVP

- [ ] Verify the selected IndicConformer/Piper Hindi preview and its restrictive voice dataset and runtime licences; obtain independently licensed, tested English and Hinglish support. Current Hindi preview uses a non-streaming recognizer and has not been tested on a device.
- [ ] Build and test model-backed low-latency voice turns only after model/retrieval/safety gates pass; implement voice activity detection, acoustic echo handling, interruption/barge-in, audio focus, Bluetooth/headsets, lifecycle, permission and privacy behavior. Test noise, network isolation, CPU, memory and battery. Current voice is bounded half-duplex and uses fixed responses, not uninterrupted conversation.

## 5. Quality, security and accessibility

- [ ] Add comprehensive unit, instrumented and end-to-end tests for all FR-1–FR-21, NFR-1–NFR-12 and DR-1–DR-8; include offline/airplane mode, connectivity transitions, empty results, emergency bypass, stale caches, malicious model output, permissions, process death and migrations. Verify every SRS section 7 pass condition rather than relying on CI compilation.
- [ ] Test real Android 10+ arm64 devices, 6 GB and lower-end phones, multiple screen sizes and foldables, rotation, 200% text scaling, long translations, TalkBack, touch targets, contrast, one-handed use, light/dark themes and reduced motion. Fix visual, keyboard, focus and navigation defects before release.
- [ ] Audit app/network security, HTTPS, dependency vulnerabilities and licences; ensure private storage, minimal permissions, no sensitive logs, correct backup behavior and no credentials in the APK. Verify network and speech-provider privacy disclosures; test behavior when every external call fails.
- [ ] Review all ODbL and CC BY-SA attribution/share-alike obligations, model licence, map-provider terms and all bundled dependency notices. Complete privacy policy, support/contact, data deletion and distribution documentation.

## 6. Acceptance and production release

- [ ] Prepare an independently reviewed **150-question held-out set**, independent of external training. Re-run after every training round; record at least **80% grounded accuracy**, **90% correct refusals**, **zero invented hours/prices/phone numbers** and all other specified language/safety outcomes (NFR-3, NFR-4, DR-7). Existing evaluation tooling has no real results.
- [ ] Complete all SRS section 7 checks, including airplane-mode operation after installing a pack, network-on/off integration tests, interruption/recovery, note freshness, privacy and licence audit.
- [ ] Run the required **10-tester, three-day field trial** with no wrong safety advice; collect consented feedback without personal data, fix problems and re-test. Never represent simulated tests as field results.
- [ ] Decide Play Store versus sideload distribution; configure protected production signing, versioning, reproducible/reviewed CI, release notes, crash reporting only with a privacy review/consent, staged rollout, rollback, support and update processes. Debug alpha signing is not production signing.

Start with actual model metadata and a physical-phone runtime test, while preparing verified data and licences in parallel. Do not claim a release date or completion until the evidence above exists. Detailed source preparation and verification commands are in `DATA_PACKS.md`, `LLM_DEPLOYMENT.md`, `EVALUATION.md`, `VOICE.md` and `TO_VERIFY.md`.
