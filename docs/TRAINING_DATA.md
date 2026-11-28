# Training-data preparation — provisional

This is preparatory tooling, not an accepted training set. No real region packs, safety examples, reviewer approvals, larger-model draft generation or `train.jsonl` exist yet. The Phase 1 phone gate and Phase 2 data-review gate remain open.

A **JSONL** file contains one JSON object per line. The eventual chat training file contains a `messages` array with system, user and assistant entries. A review queue is a CSV file listing examples that must be manually checked before the cleaner writes a training file.

## What is implemented

`generate_data.py` accepts exactly one verified pack per target area, uses only checked place rows and current safety notes, fingerprints each SQLite input, and constructs deterministic template drafts with fixed random seed 42. It creates exactly 2,000 distinct examples: 700 grounded, 600 offline/unknown, 400 safety-first and 300 tool calls. Each category has 40% English, 30% Hindi and 30% Hinglish examples. The queue contains all 400 safety examples plus a seeded 20% sample of the other 1,600, for 720 total.

Grounded replies use the exact name and category in checked rows. Unknown examples cover weather, road status, hours, prices, permits and empty retrieval. Current permit-rule examples refuse offline. Tool examples use the tentative fixed JSON contract `{"name":"get_weather","arguments":{"place_name":"..."}}`, `nearby_places` with `category`, or `get_safety_note` with `topic`; the later app must implement and validate this exact contract or a documented migration must regenerate the dataset. These are training drafts, not calls to real services. Source-label rendering and emergency bypass remain app responsibilities.

English safety drafts can quote short reviewed safety-note text verbatim for non-permit topics; drafts for permits refuse to assert current rules. Because the pack schema does not yet contain reviewed Hindi or Hinglish translations, those safety drafts explicitly say no verified guidance in that context is available rather than pretending to translate a note. This is a major quality gap, not completed multilingual safety coverage. The tool does not semantically prove that an input note is correct, non-stale in meaning, or free of live facts: review every safety item against authoritative sources, and **reject** any note or example that asserts current weather, road conditions, prices, hours or permit rules without appropriately aged live/cache data.

`clean_data.py` reloads and verifies the same packs, recomputes the complete deterministic draft set from their fingerprints, checks exact schema/content and duplicates, and requires `yes` in every required review row. It then writes chat JSONL without the review metadata. It refuses changed drafts, changed review text, missing/duplicate approvals and existing output files. These checks prove template consistency with the supplied rows, **not** that the supplied rows or human approvals are truthful. An approver must actually inspect every required item. Do not add names, phone numbers or other personal identifiers to the review CSV.

The template-only drafts do **not** meet the reference spec's larger-model generation step and may be repetitive. A later, consented larger-model drafting process needs a source-grounding validator, safety review and independent evaluation before training. Nothing here establishes model-token counts, Hindi quality, performance, zero hallucinations, or permission to distribute the dataset/model.

## Commands after real packs exist

These commands assume that verified, reviewed packs exist at the three listed paths. They cannot work before that prerequisite. From the repository root on Linux or macOS:

```sh
python3 training/generate_data.py --pack data/packs/kullu-manali.sqlite --pack data/packs/shimla.sqlite --pack data/packs/rishikesh.sqlite --out-dir training/generated/run-01
```

Expected: `Generated 2000 drafts and 720 mandatory reviews (seed 42).` The new directory contains `draft.jsonl` and `review_queue.csv`; existing directories are not overwritten. Open the CSV in a spreadsheet or text editor. For each row, compare the context, question and answer with the source pack and authoritative sources, and enter `yes` in `approved` **only if correct and safe**. A leading apostrophe may be added to potentially formula-like cells to protect spreadsheet users; leave the context/question/answer columns unchanged. Do not approve inaccurate, unsafe or unverified facts. Fix the source data or templates and generate a new run directory instead of editing a draft.

After every one of the 720 items has actually been reviewed and approved, run:

```sh
python3 training/clean_data.py --pack data/packs/kullu-manali.sqlite --pack data/packs/shimla.sqlite --pack data/packs/rishikesh.sqlite --draft training/generated/run-01/draft.jsonl --review training/generated/run-01/review_queue.csv --output training/generated/run-01/train.jsonl
```

Expected: `Validated 2000 distinct reviewed-source examples` followed by the output path. With any blank, rejected or missing review, changed draft, changed pack or existing output, the command fails without writing a new training file. On Windows PowerShell use `py -3` instead of `python3`. Use `--help` on each script for options. Generated files are ignored by Git; do not commit raw datasets, keys or model weights.

## Before training

Verify every source and licence, add reviewed Hindi/Hinglish safety notes and adequate data diversity, confirm each example and context fits the chosen model's token limits, use an independently held-out evaluation set, and complete the mandated review. The fixed phone benchmark, model choice and Phase 2 acceptance must still be resolved. A passing cleaner is not model evaluation or release approval.
