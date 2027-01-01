# GhumiGhumi: plan for a publishable travel guide

**Status:** planning document, not release approval. Prepared against the repository at main commit `8b6e8b74d071a0eb8c9e6eb5b5c5ee188deb0870`. Verify all evidence against the actual release candidate. The original requirements, especially SRS section 7, remain authoritative; approved exceptions are in [DECISIONS.md](DECISIONS.md). Dates, owners and estimates below are proposals, not commitments.

## 1. Define the release

**Proposed goal:** a production Android travel guide for Kullu–Manali, Shimla and Rishikesh, useful offline after a user installs reviewed region data, with optional live information and explicitly limited emergency assistance. English, Hindi and Hinglish interface and documented model capabilities are required. The original SRS covers three regions; a smaller public launch requires the owner to explicitly revise the scope and acceptance criteria first.

**Do not claim:** turn-by-turn navigation, current road conditions, medical advice, emergency-service coverage, uninterrupted voice, complete offline maps or guaranteed model performance unless independently implemented and verified. The app must not encourage interaction while driving.

**Owner decisions before implementation:**
1. Distribution: Google Play, direct APK, or both; target markets, pricing and commercial intent. Store requirements change; check current official requirements when submitting.
2. Scope: original three-region SRS or a separately approved one-region pilot; desired live features, offline maps, location, and supported languages.
3. Model and voice: on-device only or separately consented cloud fallback; whether voice is essential at launch; model/voice licensing and update policy.
4. Devices and budgets: target Android versions, device classes, performance targets, team capacity, data/provider budget and support arrangements.
5. Who owns product/safety sign-off, source review, legal/privacy review and operations. No self-certification of an unperformed review.

## 2. Baseline: what exists and what does not

- The app has Compose UI, drawer and Settings, debug-only opt-in ungrounded model chat, guarded production inference, model download/integrity scaffolding, a consented online map, local pins, bounded Hindi voice preview and a 112 dialer shortcut.
- The guarded travel-generation switch is **off**; the debug chat exception is not a production safety acceptance. Emergency keyword checks are incomplete.
- No reviewed production region packs or app pack installer/retrieval exist. Offline tiles, verified live data, live location and verified state helplines are not implemented. The SOS card says state helplines and coordinates are unavailable.
- No real-device inference/voice acceptance, independent held-out model results, field trial or comprehensive accessibility acceptance has been recorded in the repo. CI success is not device evidence.
- A debug-signed [alpha.7](https://github.com/Sarthak-Dhiman151/GhumiGhumi/releases/tag/v0.3.0-alpha.7) was publicly published. The runtime's exact complete corresponding source and transitive notices, project/app licence compatibility, model rights and Piper voice terms remain unresolved. An alpha label is not clearance.

## 3. Workstreams and release gates

### A. Ownership, safety and compliance — start immediately

**Owner:** product owner + legal/licensing reviewer + safety lead.

- Inventory the APK, native libraries, downloaded models, voice assets, data and maps: exact versions, source, rights, licences, notices, modification history, build inputs and distribution channels. Determine the app's own licence and compatibility.
- For the sherpa/eSpeak static runtime, establish exact corresponding source and applicable source, notice, installation-information and other obligations, including transitive prebuilt dependencies; provide the required materials or replace/remove the component after review. Do not equate a checksum or upstream link with compliance.
- Independently review all model and dataset rights, including the optional Piper voice's non-commercial dataset restriction, and replace it or obtain suitable rights if required. Audit OSM ODbL, Wikimedia attribution/share-alike, map-provider terms and downstream redistribution of packs and tiles.
- Review the already-public alpha and any existing artifacts under the intended distribution policy; document and carry out the owner's corrective decision with an appropriate reviewer. Do not assume a disclaimer resolves obligations.
- Define a safety case: supported and excluded use, failure modes, emergency and live-fact handling, stale-data policy, threat model and escalation/incident owner. Obtain jurisdiction-specific legal/privacy advice where appropriate.

**Exit evidence:** reviewed component and data inventory, licence/rights decisions and required notices/source/attribution, review of current distributions, approved safety case and owners. Unresolved obligations are a launch blocker, not a documentation-only issue.

### B. Physical-phone feasibility and model choice

**Owner:** Android/ML engineer; independent reviewer for measurement.

- On a real arm64 6 GB phone and the lower-end device required by the SRS, identify exact hardware/OS, model revision, bytes/hash and software build. Test model/template load, correct UTF-8, English/Hindi/Hinglish behavior, memory and thermal impact, cancellation, process death and recovery.
- Measure cold load, time to first token and first *visible* token, token rate, PSS/peak memory, battery/heat and sustained 30-minute behavior. Existing requirements specify first token <3 s, >=8 tokens/s, <2.5 GB RAM and no crash during 30 minutes; confirm the precise measurement conditions in the SRS. The benchmark's token timer excludes model initialization, so report both.
- Test downloads and integrity under real CDN redirects, intermittent connectivity, low storage, cancellation, resume, notification permissions and removal/selection races. Document compatibility and fallback when a device cannot run a model.
- Select a candidate based on measured quality, languages, safety and rights, not the Lite/Standard/Plus UI labels or a RAM-only recommendation. The approved exception to the original size/quantization rule applies only to the three named catalogue models; do not assume it changes other gates.

**Exit evidence:** reproducible device reports and signed runtime/model decision; passing thresholds or an explicit requirements change—not a CI build or desktop benchmark.

### C. Reviewed regional data and offline delivery

**Owner:** data lead + independent local/source reviewers + Android engineer.

- Define and review boundaries and categories. Obtain timestamped, appropriately licensed OSM extracts; verify at least 50 distinct key places per region, including names, categories, coordinates, source and actual review dates. Record omissions, languages and update cadence.
- Prepare and independently review altitude, night-driving, monsoon and permit safety notes, official emergency numbers where applicable, and Hindi/Hinglish translations. Record provenance and review dates; do not treat mutable permit rules, prices, hours, weather or closures as timeless facts.
- Use [DATA_PACKS.md](DATA_PACKS.md) to build versioned SQLite/FTS5 packs; verify FTS support and queries on target Android devices, data integrity, attribution, review dates and stale-note behavior. A script PASS is structural evidence, not proof of factual accuracy or rights.
- Implement authenticated/versioned pack metadata and a user-initiated installer with explicit network/size disclosure, integrity checks, progress, retry/resume, cancellation, storage checks, atomic staging, updates, rollback and deletion. A bad update must not destroy the last valid pack. Display version/date and attribution.
- Choose map/tiles whose licence and provider terms permit the actual offline usage; implement download, storage, attribution and offline MapLibre rendering, and respect current provider limits.

**Exit evidence:** reviewed source and attribution ledger, pack build/review records for all launch regions, successful Android installation and airplane-mode/recovery tests, and a data refresh/expiry owner.

### D. Grounded travel answers and safe routing

**Owner:** Android/ML engineer + safety lead + independent evaluators. Depends on B and C.

- Implement local retrieval over installed packs with provenance, freshness, relevance thresholds and location-aware filtering where consented. Return an honest no-evidence response if support is missing; cite source and date in the UI.
- Implement and test a single routing policy before any model call for emergency, current-information, offline/online and missing-data cases. Direct emergency entry must work independently of the model; disclose that keyword matching is incomplete. Verify helplines from official sources and location availability rather than inventing values.
- Add bounded model prompts, tool/output schemas, cancellation and output handling. Test malicious/untrusted retrieved content, prompt injection, unsupported citations, stale data, mixed languages and hallucinated numbers. Prompt instructions and keywords alone are not proof of safety.
- Only consider opening the production travel-generation gate after evidence, independent review and SRS acceptance. Remove or keep debug-only ungrounded features out of release builds; verify that directly in the release artifact.

**Exit evidence:** router, retrieval and model integration test results; traceable answer/source records; documented independent safety decision to open the gate. A model-only benchmark does not qualify.

### E. Location, live information and optional voice

**Owner:** Android engineer + privacy lead + data/safety reviewer. Scope each as required for the agreed release.

- For location: clear rationale and runtime permission, approximate/precise choice where applicable, no-fix/stale-fix and denied-permission behavior, local storage/retention policy, and no implicit sending of coordinates. Test the map and emergency UI without a fix.
- For weather, road conditions, hours and permits: choose authorized providers, assess licences, coverage, privacy, quotas, costs and reliability; display source, timestamp and age. When unavailable or stale, say so instead of guessing. Do not cache or redistribute against provider terms.
- For Hindi voice, validate on-device recognition/synthesis accuracy, pronunciation, permission, quiet/noisy conditions, hardware, Bluetooth, audio focus, interruption, cancellation and background behavior. Do not claim English/Hinglish speech support until separately implemented and tested. Any cloud processing requires informed opt-in and a disclosure of exactly what leaves the device. Voice is not hands-free driving validation.

**Exit evidence:** permission/privacy review, provider contracts/terms, failure-mode tests and documented device/voice results for each enabled feature. Disable unfinished optional features rather than falsely presenting them as available.

### F. Quality, security, accessibility and operations

**Owner:** QA lead + Android/security/privacy leads.

- Add unit, integration, instrumented and end-to-end tests for original FR/NFR/DR requirements. Exercise airplane mode, stale data, no results, retries, app updates, corrupted packs, process death, low storage/memory, denied permissions, malicious inputs, connectivity transitions and SOS/dialer behavior.
- Test actual supported Android versions and screen sizes, cutouts, landscape, keyboard, 200% font scaling, translated text, TalkBack, focus order, touch targets, contrast and dark mode. Measure responsiveness, startup, memory, storage and battery. CI and static source assertions do not substitute for these checks.
- Review network and data flows, dependency vulnerabilities, app permissions, secure storage, logging, backups, secret handling and release configuration; verify model/pack provider disclosure and third-party SDK behavior. Define abuse/incident response and patch ownership.
- Specify privacy policy, user support, contact, deletion/retention, consent, accessibility statement and release claims matching actual behavior. Re-check applicable Play policies (target SDK, Data safety and declarations, permissions, content rating, testing and account requirements) immediately before submission; requirements depend on account and distribution.
- Configure production signing/key custody, release AAB/APK, versioning, CI provenance, artifact integrity, staged rollout, monitoring with privacy review, rollback and recovery. Never commit keys or credentials; debug signing is not production signing.

**Exit evidence:** issue-tracked QA matrix with no unresolved release-blocking defects, security/privacy and accessibility review, signed release artifact and operational runbook.

### G. Independent evaluation, trial and sign-off

**Owner:** evaluation lead and safety reviewer, independent of the model/training effort.

- Create and independently review a real **150-question held-out** set, separate from training and covering each launch language, relevant grounded questions, unanswerable requests and safety scenarios. Record sources, reviewer, model, pack and app versions. The existing tool documents >=80% grounded accuracy, >=90% correct refusals, >=95% language matches and zero marked invented facts; confirm all original SRS requirements and evaluation methodology before use.
- Run actual release-candidate answers, human-score every response, investigate failures and rerun after changes. Explicitly test invented hours/prices/phone numbers, emergency routing, current-information refusal, prompt injection and unsupported citations. Automated scores do not establish correctness.
- Complete the SRS's **10-tester, three-day field trial**, including its no-wrong-safety-advice condition, with informed participants and an incident process; record real results and re-test fixes. Do not interpret a small trial as proof of universal safety.
- Product, safety, data, legal/privacy and engineering owners review the evidence and approve or reject release. Verify open defects, pack freshness, provider availability, source/notice delivery, release signature and store listing before rollout.

**Exit evidence:** independently reviewed evaluation and field reports, complete SRS traceability matrix, named sign-offs and a release/rollback decision.

## 4. Milestones, dependencies and rough scheduling

The estimates below assume **2 Android/ML engineers**, a part-time data/review team, a QA lead and access to legal/safety reviewers and real phones. They are person-capacity-sensitive ranges, not commitments; sourcing, rights and human review can take longer. Workstreams can overlap. Calendar estimates exclude unpredictable external approvals and rework.

| Milestone | Proposed duration | Dependency / outcome |
| --- | --- | --- |
| M0: scope, safety, rights triage | 1–2 weeks | Confirm release and owners; inspect already-public alpha; choose devices and evidence. |
| M1: phone feasibility | 2–4 weeks | Run the real model/voice/download tests; choose a viable candidate or revise plan. In parallel, resolve rights and prepare data. |
| M2: first reviewed region + installer prototype | 4–8 weeks | Source/review Kullu–Manali; build pack, Android installation, offline retrieval and recovery. A prototype is not the three-region SRS release. |
| M3: grounded end-to-end pilot | 4–8 weeks | M1 + M2: integrate retrieval, routing and citations; run early safety evaluation on real devices. |
| M4: complete launch scope | 4–10 weeks | Complete all approved regions, maps, language/voice/live features and compliance work. Can overlap M3, subject to reviewers and provider terms. |
| M5: independent acceptance and rollout | 3–6+ weeks | Freeze candidate; evaluation, 10-person/three-day trial, remediation, security/privacy review, signing and staged submission. |

**Planning range:** roughly **4–7+ months** for the full three-region scope with the assumed parallel team; slower if staffing, source reviews, licensing, provider approvals or model performance become bottlenecks. Re-estimate after M0–M1. No target follows automatically from passing a single milestone.

## 5. First four weeks: actionable backlog

1. **Product owner:** decide distribution, commercial intent, three-region versus explicitly revised pilot scope, launch voice/live requirements, and appoint data/safety/legal reviewers. Record decisions and acceptance criteria.
2. **Android engineer + QA:** run alpha.7 and current branch on a 6 GB arm64 phone; record model download, cold load, first visible response, speed, memory, 30-minute stability, voice and failures. Test notch, large text, dark mode, TalkBack and SOS.
3. **Licensing reviewer:** inventory the shipped alpha and its static runtime and models; decide source/notice/rights work and whether to replace components; assess the existing published artifact. Do not claim clearance without evidence.
4. **Data lead:** define Kullu–Manali boundaries and collect timestamped, licensed source extracts; organize independent review of 50 key places and four safety topics, with actual review dates and attribution.
5. **Android engineer:** design the pack manifest and installer using synthetic fixtures first; cover corrupt/incomplete files, atomic upgrade, rollback, offline and low-storage cases. Keep production travel generation disabled.
6. **Safety/evaluation lead:** draft threat model, routing/abstention test cases and independent held-out evaluation protocol; reserve reviewers and a separate field-test cohort.

Track each item with an owner, issue, evidence link and status; stop or rescope when an acceptance gate fails instead of silently bypassing it.

## Related project documents

- [Release roadmap](RELEASE_ROADMAP.md) and [decisions](DECISIONS.md)
- [Regional data and pack preparation](DATA_PACKS.md)
- [Runtime decision and measurement](RUNTIME_DECISION.md)
- [Independent evaluation](EVALUATION.md) and [items to verify](TO_VERIFY.md)
- [Licence inventory](LICENCES.md), [voice](VOICE.md) and [model catalogue](MODEL_CATALOG.md)
