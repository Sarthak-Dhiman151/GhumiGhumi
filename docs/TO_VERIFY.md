# To verify

- The runtime and candidate model must answer on an actual arm64 6 GB Android phone; record the device, model file and measured results in `RUNTIME_DECISION.md`.
- Confirm the model's exact licence, provenance, integrity, permitted intended use and distribution obligations before release.
- Verify state emergency helplines against official sources before adding them; do not invent numbers.
- Obtain properly licensed, timestamped original OSM extracts for Kullu-Manali, Shimla and Rishikesh. Verify geographic boundaries, missing coordinates and categories without guessing.
- Manually check at least 50 key places in each area against original sources; record real review dates. No real places or review records have been supplied yet.
- Obtain and review Wikivoyage and Wikipedia excerpts, article-to-place mappings, revision provenance, contributor attribution and exact applicable licence versions before distribution.
- Write and independently review real altitude, night-driving, monsoon and permit safety notes, with actual review dates. Do not infer helplines, current permit rules or road conditions.
- Test SQLite FTS5 and the finished packs on Android; the host tests use synthetic temporary fixtures only. Add the safety-note freshness check to the Android release build in Phase 6.
- Review all generated safety examples and a 20% sample of the rest against the sources; no real training data or human review exists yet.
- Provide reviewed Hindi and Hinglish safety-note translations; the current provisional templates refuse rather than fabricate them.
- Satisfy the spec's larger-model draft-generation step with consent, then validate every added fact against its source; deterministic templates alone are repetitive and not the specified final approach.
- Confirm the tool-call JSON schema with app integration, tokenize examples with the selected model and enforce the 1,024/120 token limits before training.
- Confirm no training safety note presents live weather, road status, hours, prices or current permit rules as static offline facts; a cleaner pass does not prove semantic safety.
- Review a real 150-question held-out set for source truth and semantic independence, then capture and human-score actual model responses. No evaluation results exist yet.

- Configure the published public Hugging Face model URL, exact byte size and SHA-256; verify model licence and release provenance. Test the in-app download, HTTPS redirects, interrupted resume, low storage, bad checksums and notifications on real Android devices.
- The new chat is a fixed-response safety-first fallback, not a model or retrieval implementation; keyword coverage, multilingual matching, router correctness and emergency behavior require independent testing.
- Test alpha UI and accessibility on real Android phones, including language changes and persistence, light/dark appearance, emergency dialer, feedback and screen sizes. GitHub debug APKs are for testing only.
- Test the opt-in OpenFreeMap map on real Android devices: rendering, gestures, lifecycle/recreation, error/retry, attribution, and no requests before opt-in or after exit. Check provider terms and dependencies before publishing. The online preview is not an offline map.
- Implement and test offline region tiles, MapLibre location dot and compliant pack downloads. Test locally saved pins, including storage failures, across app restarts and device versions. Do not prefetch OpenFreeMap tiles without enforcing its current per-download limits and User-Agent requirements.
- Test the experimental JNI session with the actual trained GGUF, embedded template, multilingual UTF-8 streaming, token counting, cancellation during model loading/prefill/decoding, lifecycle and memory on real arm64 phones. The application safety gate is intentionally closed and no real inference has been performed.
- Implement actual trusted pack retrieval, independent evidence provenance, output checks and model evaluation before connecting inference to the UI; prompt instructions and a review boolean do not establish safety.
- Test model metadata supplied through GitHub Actions with the actual public Hugging Face URL, size and SHA-256; verify provider access, terms, device downloads and production signing.
- Test voice permission, ASR/TTS availability and language packs, lifecycle/stop, silence handling, emergency bypass, accessibility, audio privacy and battery on real devices. The voice preview uses fixed responses only; it is not uninterrupted LLM conversation.
- Exercise the exclusive generation lease, cancelling during checksum, native loading and generation, repeated submissions, late callbacks and service destruction with a real model on physical phones; synthetic controller tests do not exercise JNI or Android lifecycle.

- Exercise each pinned catalogue model end-to-end on actual Android devices, including Hugging Face CDN redirects, offline re-selection, checksums, low storage, cancellation, memory pressure, template compatibility, selection/removal races and the fixed non-travel probe. Assess output quality, languages and licences separately; the probe does not validate travel safety.
