# On-device LLM pipeline and deployment

## Status and safety

This is an **experimental backend**, not a finished travel-answer feature. Three public upstream model files are now offered in the in-app catalogue; see `MODEL_CATALOG.md` for pinned metadata, the user-approved DR-4 exception and limitations. No model weights, verified region packs or phone measurements have been provided or tested. Normal travel chat still returns fixed safety-first responses. The separate debug-only, opt-in ungrounded preview can generate unverified text and Hindi voice; see `ALPHA_CHAT.md`. Grounded travel generation is hard-disabled in `InferencePolicy.TRAVEL_GENERATION_ENABLED`; the original guarded service discards raw generated text. Do not enable it merely because the code compiles.

An inference session is a loaded model plus its working memory. JNI is Android's bridge to native C++ code. The new session bridge loads a GGUF once per session, reuses its context, clears previous context before each request, and applies the GGUF's embedded chat template. It checks the actual tokenized prompt fits within 904 tokens so the 120-token reply fits within the 1,024-token context. It has cumulative-byte streaming and native cancellation, and the separate debug-only alpha service connects the session to opt-in chat. Cancellation invalidates the session, which must be reloaded. The pinned llama.cpp template implementation supports only certain templates; a GGUF with a missing or unsupported template fails rather than falling back to an assumed format. User/model chat-template compatibility remains to be tested.

The non-exported foreground service checks the configured model file's size and SHA-256 on a background thread before loading it. A single-flight generation controller keeps the session leased until cancelled native work and cleanup actually finish; session disposal happens off the main thread. See `POCKETPAL_REVIEW.md` for the architecture comparison and limits. It never receives prompts through Android intents. The policy gives emergency and live-fact refusals priority and requires non-empty reviewed evidence before a possible model request. This is scaffolding: the keyword lists are incomplete, the evidence flag is not proof of real review, no trusted pack installer/retriever is wired up, and prompt injection or invented facts are not solved. The current model output is not released or labelled as a safe answer.

Before enabling generation, implement and independently test: authenticated pack installation; Android FTS5, relevance and distance gating; emergency and dynamic-fact routing; accurate source labels and reviewed safety notes; contextual location/time rules; prompt-injection and output validation; language matching and streaming/Stop; lifecycle, cancellation and low-memory handling; the spec's 150-question evaluation, actual model licences, and real-phone performance and field tests. A model can generate plausible unsupported claims even when instructed otherwise. See `TO_VERIFY.md` and the original PDFs.

## Legacy: prepare custom build model metadata

This is retained for existing build configuration and previously queued work. New UI selection only offers the pinned catalogue; these settings do not add a fourth choice.

1. Produce a compatible, licensed 4-bit GGUF no larger than **800,000,000 bytes** and publish it as a **public, ungated** Hugging Face file. Keep the exact local file: the upload must have identical bytes. No access token is shipped in the app. Gated/private repositories and signed URLs with query parameters are not supported.
2. On Hugging Face, identify the immutable 40-character lowercase repository **commit hash** containing the exact file. Your URL must have the form `https://huggingface.co/OWNER/REPOSITORY/resolve/COMMIT_HASH/PATH/model.gguf`. Replace each placeholder with the real value; do not use `main` or add a token.
3. Install Python 3.10 or newer if needed, then open a terminal at the repository root. After placing your model at `data/raw/model.gguf` and replacing the URL below with the **real** URL, run:

   ```sh
   python3 --version
   python3 tools/model_metadata.py --model data/raw/model.gguf --url 'https://huggingface.co/OWNER/REPOSITORY/resolve/COMMIT_HASH/model.gguf'
   ```

   On Windows PowerShell use `py -3` instead of `python3`. The second command prints exactly three lines: `model.url=...`, `model.sha256=...`, `model.sizeBytes=...`; it also prints a warning that these checks do not verify model safety or compatibility. A placeholder URL, wrong header, oversized file or unreadable file returns an error, not metadata. The tool checks file bytes, not whether it is actually a 1B 4-bit model, that it has a suitable template, or that its licence permits distribution. Those checks remain your responsibility.

4. **Local Android Studio build:** retain the `sdk.dir` line in `android/local.properties` and add the three printed lines. This file is ignored by Git. Never put a token, signing password or other secret in the URL or metadata; all three values are compiled into the APK and are public. Build from the repository root:

   ```sh
   cd android
   ./gradlew :app:testDebugUnitTest :app:assembleDebug
   cd ..
   ```

   On Windows PowerShell use `.\\gradlew.bat` in place of `./gradlew`. On success expect `BUILD SUCCESSFUL` and `android/app/build/outputs/apk/debug/app-debug.apk`. An incomplete or invalid metadata set fails Gradle configuration. With all three fields absent the legacy custom model is unavailable; the three catalogue downloads remain available. The local sandbox cannot run the Android build; use a properly configured Android Studio machine or GitHub Actions.

5. **GitHub Actions option:** in the repository's **Settings → Secrets and variables → Actions → Variables**, add repository variables `GHUMI_MODEL_URL`, `GHUMI_MODEL_SHA256` and `GHUMI_MODEL_SIZE_BYTES` with the corresponding values from the tool. These are public configuration, **not secrets**. The `Android alpha build` workflow reads them for its debug APK. A push on the current working branch triggers the workflow; open the Actions run and download its `ghumighumi-alpha-debug` artifact only after it succeeds. Check the workflow's model metadata and APK hash before distributing. Existing alpha releases are not automatically replaced. A production release requires a separately managed signing key, versioning, licence review, and the unpassed safety and device gates; never commit keys or use the debug key as a production identity.

The catalogue downloader is in-app and permits only pinned HTTPS Hugging Face URLs and trusted Hugging Face redirect domains. New selection uses the fixed catalogue rather than the legacy custom-build configuration. It verifies the GGUF magic, size and checksum before installation; it does not prove provenance or safe behavior. Downloads and the new JNI path have not been exercised on an Android phone.
