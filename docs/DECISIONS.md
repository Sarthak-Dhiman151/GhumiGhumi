# Phase 0 decisions

- 2026-11-28: The user approved continuing despite the illustrative training example on page 6 of the MVP Spec. Its unsupported road and darkness claims will not be used as training data; the non-guessing, grounding, and safety rules remain mandatory. The original reference PDF is preserved unchanged.
- 2026-11-28: The user requested continuing without approval pauses. Phase 1 uses llama.cpp and a Gemma 3 1B Q4 candidate for a non-travel benchmark; no runtime gate or model decision is considered passed without the specified real-phone measurements.
- 2026-11-28: The user asked to continue. Preparatory Phase 2 tooling proceeds while the required Phase 1 phone gate remains explicitly unpassed; no fabricated production data or release acceptance is substituted for missing reviews.
- 2026-11-28: With continued work requested and real packs unavailable, add a conservative deterministic draft/review pipeline as provisional Phase 3 scaffolding. It does not replace the spec’s larger-model drafting, human reviews, multilingual safety translations, real-pack acceptance or phone gate. The initial tool-call JSON contract is documented for later integration.
