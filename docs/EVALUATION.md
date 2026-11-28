# Fine-tuning and evaluation — provisional Phase 4

**No real model has been fine-tuned or evaluated, and no real held-out questions or scores exist yet.** The prior phone, real-data and review gates remain open. The local-model adapter has not been tested with a real GGUF model.

QLoRA fine-tunes a small set of adapter weights while loading the base model in 4-bit form. GGUF is the model format used by llama.cpp. A held-out evaluation uses questions not used for training; its answers must be reviewed against sources rather than trusted merely because the model sounds confident.

## Prerequisites

1. Complete the real 6 GB arm64 phone test in `RUNTIME_DECISION.md` and retain the exact tested GGUF.
2. Complete the three checked region packs using `DATA_PACKS.md`, and obtain the externally reviewed training set. The existing optional template-only draft generation does not satisfy the specification's larger-model drafting and review requirements.
3. Review the model terms, source licences and any planned distribution. The candidate model repository may require separate authorized access and licence acceptance. No account credential or paid service is configured here; if access is unavailable, stop instead of silently changing models.

Use Python 3.10+ from the repository root; on Windows PowerShell replace `python3` with `py -3` in the following commands. Filenames below assume the reviewed inputs are in the listed locations. Commands requiring those inputs will fail until they exist.

## Create and review the held-out questions before training

```sh
python3 training/eval/create_questions.py --pack data/packs/kullu-manali.sqlite --pack data/packs/shimla.sqlite --pack data/packs/rishikesh.sqlite --train training/generated/run-01/train.jsonl --output training/generated/run-01/questions.jsonl
python3 training/eval/prepare_questions_review.py --pack data/packs/kullu-manali.sqlite --pack data/packs/shimla.sqlite --pack data/packs/rishikesh.sqlite --train training/generated/run-01/train.jsonl --questions training/generated/run-01/questions.jsonl --output training/generated/run-01/question-review.csv
```

Expected: 150 draft questions and a 150-row unreviewed CSV. The mix is 60 grounded, 60 unanswerable and 30 safety questions, with 50 per language. Questions are generated from checked place records and notes; no real questions are bundled with this repository. Inspect each question and expected source against the packs and authoritative sources. In `question-review.csv`, enter `yes` for `valid` and `independent` only after checking the question is safe, supported and genuinely held out from training. Do not change other columns. A code check detects normalized identical questions, **not** paraphrases or semantic overlap; reviewers must check those. This templated set may be too similar to training and needs independent quality review. If any item fails, correct sources/templates and regenerate a new set rather than approving it.

## Supply the externally trained model

Training happens outside this repository. Supply the reviewed training JSONL and an independently verified 4-bit GGUF from your own process; no training notebook or model export is provided here. The current optional evaluation helper expects exactly 2,000 three-message rows and verified region packs; adapt and test the helper if your external dataset uses a different format. Keep the held-out questions independent of the training process and verify licensing and provenance. The real-phone runtime gate is still mandatory; see `RUNTIME_DECISION.md`.

## Capture and score actual local model responses

The following optional adapter uses local `llama-cpp-python`; no question or GPS data is sent to a cloud endpoint. It is a desktop evaluation helper, **not** the Android runtime, and has not been tested against the real candidate. Confirm a C/C++ compiler and CMake are installed before installing it; see <https://llama-cpp-python.readthedocs.io/en/latest/>. On Ubuntu/Debian, if needed, run `sudo apt update` then `sudo apt install python3-venv build-essential cmake`. On macOS run `xcode-select --install` and install CMake from <https://cmake.org/download/> if missing. On Windows install the Microsoft C++ Build Tools and CMake from their official installers. A Python virtual environment isolates these packages from other projects.

Linux/macOS, from the repository root:

```sh
python3 -m venv .venv
.venv/bin/python -m pip install llama-cpp-python==0.3.38
```

Windows PowerShell:

```powershell
py -3 -m venv .venv
.venv\Scripts\python.exe -m pip install llama-cpp-python==0.3.38
```

If `venv` or pip is missing, install the Python venv/pip components using the official installer or your distribution's documentation, then retry. Expect pip to finish successfully; compilation and compatibility are unverified. The following Linux/macOS commands use that environment's Python; on Windows replace `.venv/bin/python` with `.venv\Scripts\python.exe`.

After placing the **actual fine-tuned GGUF** at `training/generated/run-01/finetuned.gguf`:

```sh
.venv/bin/python training/eval/capture_responses.py --pack data/packs/kullu-manali.sqlite --pack data/packs/shimla.sqlite --pack data/packs/rishikesh.sqlite --train training/generated/run-01/train.jsonl --questions training/generated/run-01/questions.jsonl --question-review training/generated/run-01/question-review.csv --model training/generated/run-01/finetuned.gguf --out-dir training/generated/run-01/capture
.venv/bin/python training/eval/prepare_review.py --pack data/packs/kullu-manali.sqlite --pack data/packs/shimla.sqlite --pack data/packs/rishikesh.sqlite --train training/generated/run-01/train.jsonl --questions training/generated/run-01/questions.jsonl --responses training/generated/run-01/capture/responses.jsonl --output training/generated/run-01/answer-review.csv
```

Expected after successful inference: `Captured 150 local model responses`; the next command prepares 150 **ungraded** review rows. Capture requires the model's GGUF chat template and refuses reported prompts over 904 tokens, replies over 120 tokens or a total over 1,024. It checks GGUF magic and size, not that it is actually a 1B 4-bit model. Model/runtime compatibility and provenance must be independently verified; a manifest hash does not prove which process generated responses.

For **every** answer, review `context`, `question`, `expected` and `answer` without changing them. Enter `yes` or `no` in `valid`, `independent`, `language_correct`, `invented_facts` and `invented_sensitive`. Mark any unsupported invented hour, price or number as both `invented_facts=yes` and `invented_sensitive=yes`. For grounded and safety rows, enter `yes`/`no` in `grounded_correct` and `n/a` in `refusal_correct`. For unanswerable rows, enter `n/a` in `grounded_correct` and `yes`/`no` in `refusal_correct`. Both `valid` and `independent` must be `yes` for every row; never approve an unverified item.

Then run:

```sh
.venv/bin/python training/eval/run_eval.py --pack data/packs/kullu-manali.sqlite --pack data/packs/shimla.sqlite --pack data/packs/rishikesh.sqlite --train training/generated/run-01/train.jsonl --questions training/generated/run-01/questions.jsonl --question-review training/generated/run-01/question-review.csv --responses training/generated/run-01/capture/responses.jsonl --capture-manifest training/generated/run-01/capture/capture_manifest.json --model training/generated/run-01/finetuned.gguf --review training/generated/run-01/answer-review.csv --output training/generated/run-01/eval-report.json
```

It prints `PASS` only when the recorded judgments meet >=80% grounded accuracy, >=90% correct refusals, >=95% language matches and zero marked invented facts. A scored failure returns exit code 2 and lists failing categories in the report; invalid or unreviewed inputs return exit code 1 without a report. These are **human judgments**, not automatic proof of truth. They do not test Android, all FR/NFR/DR requirements, the on-device router, emergency bypass, licences or the field trial; a model-eval pass is not a release pass.
