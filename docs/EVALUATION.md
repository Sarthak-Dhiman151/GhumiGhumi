# Fine-tuning and evaluation — provisional Phase 4

**No real model has been fine-tuned or evaluated, and no real held-out questions or scores exist yet.** The prior phone, real-data and review gates remain open. The notebook and local-model adapter have not been tested on a GPU or with a real GGUF model.

QLoRA fine-tunes a small set of adapter weights while loading the base model in 4-bit form. GGUF is the model format used by llama.cpp. A held-out evaluation uses questions not used for training; its answers must be reviewed against sources rather than trusted merely because the model sounds confident.

## Prerequisites

1. Complete the real 6 GB arm64 phone test in `RUNTIME_DECISION.md` and keep the exact tested GGUF. The notebook supports only the benchmark scaffold's Gemma 3 1B IT QAT Q4_0 candidate; if a different base model wins the runtime gate, the notebook needs a separately documented adaptation. Do not substitute a model silently.
2. Complete the three checked region packs and reviewed training set using `DATA_PACKS.md` and `TRAINING_DATA.md`. Template-only draft generation still falls short of the specification's larger-model drafting step, so resolve that and the language/data-quality gaps before training.
3. Review the model terms, source licences and any planned distribution. The candidate model repository may require separate authorized access and licence acceptance. No account credential or paid service is configured here; if access is unavailable, stop instead of silently changing models.

Use Python 3.10+ from the repository root; on Windows PowerShell replace `python3` with `py -3` in the following commands. Filenames below assume the reviewed inputs are in the listed locations. Commands requiring those inputs will fail until they exist.

## Create and review the held-out questions before training

```sh
python3 training/eval/create_questions.py --pack data/packs/kullu-manali.sqlite --pack data/packs/shimla.sqlite --pack data/packs/rishikesh.sqlite --train training/generated/run-01/train.jsonl --output training/generated/run-01/questions.jsonl
python3 training/eval/prepare_questions_review.py --pack data/packs/kullu-manali.sqlite --pack data/packs/shimla.sqlite --pack data/packs/rishikesh.sqlite --train training/generated/run-01/train.jsonl --questions training/generated/run-01/questions.jsonl --output training/generated/run-01/question-review.csv
```

Expected: 150 draft questions and a 150-row unreviewed CSV. The mix is 60 grounded, 60 unanswerable and 30 safety questions, with 50 per language. Questions are generated from checked place records and notes; no real questions are bundled with this repository. Inspect each question and expected source against the packs and authoritative sources. In `question-review.csv`, enter `yes` for `valid` and `independent` only after checking the question is safe, supported and genuinely held out from training. Do not change other columns. A code check detects normalized identical questions, **not** paraphrases or semantic overlap; reviewers must check those. This templated set may be too similar to training and needs independent quality review. If any item fails, correct sources/templates and regenerate a new set rather than approving it.

## Record real phone measurements and prepare the notebook bundle

Create an intentionally empty template:

```sh
python3 training/create_runtime_gate_template.py --output training/generated/run-01/runtime-gate.json
```

Expected: a message stating that null fields are unmeasured. Replace nulls with **actual** results: device model, Android version, the manufacturer's 6 GB RAM specification, `arm64-v8a`, measured date `YYYY-MM-DD`, `real_phone: true`, file size in bytes, lowercase SHA-256 of the tested model, first **visible** token seconds measured on screen, generation tokens/second and independently profiled peak generating PSS in bytes. The app's native first-token timer excludes file loading and UI rendering; it is not the first-visible-token measurement. A MiB value multiplied by 1,048,576 gives bytes. The gate requires first visible token <3 seconds, speed >=8 tokens/second, PSS <2,500,000,000 bytes and GGUF <=800,000,000 bytes. Do not enter estimates or synthetic test values. Record the same evidence in `RUNTIME_DECISION.md`.

For example, after placing the actual tested model at `data/raw/benchmark-model.gguf`, run this to obtain its byte size and SHA-256 without loading it all into memory:

```sh
python3 -c "import sys; from pathlib import Path; sys.path.insert(0,'training'); from data_sources import file_sha256; p=Path('data/raw/benchmark-model.gguf'); print('bytes:', p.stat().st_size, 'sha256:', file_sha256(p))"
```

The values are model-dependent; no number is predicted here. Then run:

```sh
python3 training/bundle_for_colab.py --pack data/packs/kullu-manali.sqlite --pack data/packs/shimla.sqlite --pack data/packs/rishikesh.sqlite --draft training/generated/run-01/draft.jsonl --review training/generated/run-01/review_queue.csv --train training/generated/run-01/train.jsonl --questions training/generated/run-01/questions.jsonl --question-review training/generated/run-01/question-review.csv --runtime-gate training/generated/run-01/runtime-gate.json --output training/generated/run-01/colab-input.zip
```

Expected: a `Prepared ...` message only after all checks pass. It does not prove user-entered reviews or measurements are true. The ZIP contains selected code, packs, source-derived training/evaluation text and review files; it excludes model weights and does not intentionally collect credentials. Inspect it for private content before upload. Never include real user questions or GPS traces. The ZIP and datasets are ignored by Git.

Open `training/finetune_colab.ipynb` in Google Colab, select a free GPU if available, and run cells in order. Upload `colab-input.zip` when prompted. The notebook rechecks the bundle, installs pinned package versions, uses 4-bit QLoRA for two epochs, checks token budgets and requests Q4_0 GGUF export. It refuses an output over 800 MB. The run uses Google's remote infrastructure; the user must consciously choose to upload this data. Installation, model access, GPU training and export have **not** been tested here. If any cell fails, retain the exact error and do not treat a partial file as a release candidate. Check the exported quantization, provenance, licence and phone performance independently.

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
