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
