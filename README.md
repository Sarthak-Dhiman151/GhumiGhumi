# GhumiGhumi — Android travel guide (in development)

This project is planned as an offline-first Android travel guide for Kullu-Manali, Shimla and Rishikesh. The current Android app has an in-app model-download setup, Material 3 five-screen alpha interface, language and appearance settings, a dialer shortcut and local anonymous feedback counts; chat can only return fixed safety-first refusals. A bounded Hindi voice preview is being integrated with locally downloaded sherpa-onnx IndicConformer and Piper models for those fixed responses; it is not uninterrupted model-backed voice chat (see `docs/VOICE.md`). A developer-only benchmark remains available in debug builds. There is no published model configuration, verified region pack or field-test result yet; the existing prerelease APK is a debug-only interface preview. The required real-phone runtime gate has not been passed.

## The terms used here

- **Git** tracks changes to project files. A repository is the project folder together with its change history.
- **Python** runs the data and setup scripts. Use Python 3.10 or newer.
- **Android Studio** is the Android development application. The **Android SDK** supplies Android build tools; the **NDK** supplies native-code tools needed later for the model runtime.
- A **JDK** provides the Java tools Android builds need. This project checks for JDK 17; Android Studio's own runtime does not necessarily put JDK 17 on your terminal's PATH.
- An **SLM** is a small language model that generates text. Later, it will run on the phone; no model has been selected or tested yet.
- **SQLite** stores data in a local file, and **FTS5** is its full-text search feature. A region pack will contain a local database and offline map tiles; none is available yet.
- **arm64** is a phone processor architecture. The planned app targets arm64 phones running Android 10 or newer.

## Before running commands

Open a terminal **in the root of this repository** (the folder containing this README). In Android Studio, open the `android` folder as the project after it is available on your machine. If working in Arena, use the repository terminal provided with this session.

On Linux or macOS, run:

```sh
python3 --version
git --version
```

On Windows, open PowerShell and run:

```powershell
py -3 --version
git --version
```

Expect Python 3.10 or later and a Git version. If a command is missing or the Python version is older, follow the relevant installation steps below, close and reopen the terminal, and run both commands again. The `py -3` command is the Windows Python launcher, installed with the standard Python installer.

## Install anything missing

1. **Python:** On Windows or macOS, use the official installer at <https://www.python.org/downloads/>; on Windows include the Python launcher and choose the option to add Python to PATH. On Ubuntu/Debian, open a terminal and run `sudo apt update` then `sudo apt install python3`; `sudo` asks for your computer account password. Recheck the version above; if the distribution supplies an older version, install a supported Python version using the official Python downloads/instructions. Other Linux distributions: use your distribution's Python 3 package or its documented installation method.
2. **Git:** Install using <https://git-scm.com/install/> for Windows or macOS. On Ubuntu/Debian run `sudo apt update` then `sudo apt install git`. Other Linux distributions: use the distribution's Git package. Reopen the terminal and check `git --version`.
3. **JDK 17:** Install the JDK (not only the JRE) for your OS from <https://adoptium.net/temurin/releases/?version=17>. On Windows select the installer's options to set `JAVA_HOME` and add Java to PATH if offered. On Ubuntu/Debian, alternatively run `sudo apt update` then `sudo apt install openjdk-17-jdk`. On macOS, after installing, run `export JAVA_HOME="$(/usr/libexec/java_home -v 17)"` and `export PATH="$JAVA_HOME/bin:$PATH"` in each new terminal. Reopen the terminal as needed, then run `java -version` and `javac -version`; both should report version 17. If they report a different version, select the installed JDK 17 in your OS's PATH and retry.
4. **Android Studio and SDK:** Install Android Studio using the instructions at <https://developer.android.com/studio/install>. Start it and finish its setup wizard, allowing it to install the Android SDK. In Android Studio open **Settings > Languages & Frameworks > Android SDK** (on macOS, **Android Studio > Settings**); note the SDK Location shown there. Menus can differ by Studio version; use Settings search for “Android SDK” if necessary.
5. **NDK:** In that Android SDK window, select the **SDK Tools** tab, tick **NDK (Side by side)**, click **Apply**, accept any licence prompts and wait for installation. For this benchmark, tick **Show Package Details** and install NDK **27.0.12077973** and CMake **3.22.1**. The setup checker only confirms that some NDK installation is present.

The install pages and SDK setup require internet access and sufficient free disk space. They are for preparing a developer computer; the eventual app's offline-first behaviour is a separate requirement.

## Check the setup

From the repository root, run on Linux or macOS:

```sh
python3 tests/check_setup.py
python3 -m unittest discover -s tests -p 'test_*.py' -v
```

On Windows PowerShell, run:

```powershell
py -3 tests/check_setup.py
py -3 -m unittest discover -s tests -p 'test_*.py' -v
```

The checker prints one `OK` or `MISSING` line for Python, Git, JDK 17, Android Studio, Android SDK and NDK. Once all are installed and detected, expect `Result: all Phase 0 tool checks passed.` and exit code 0. A missing check returns exit code 1; follow the installation steps and run it again. It checks presence and reported Java versions, not whether an Android project can build.

The Python unit tests should end with `OK`; their runtime varies. If Studio or the SDK is installed in a nonstandard location, pass the paths printed by Studio (substitute your real paths and keep the quotes):

```sh
python3 tests/check_setup.py --studio-path "/path/to/android-studio" --sdk-path "/path/to/Android/Sdk"
```

On Windows use the same arguments with `py -3 tests/check_setup.py` and Windows paths. `python3 tests/check_setup.py --help` (or `py -3 tests/check_setup.py --help` on Windows) lists the options. If a check still fails, share the complete output; do not include passwords or keys.

## Project folders

- `docs/`: original MVP Spec, PRD and SRS PDFs, decision log and verification documents. See `docs/RELEASE_ROADMAP.md` for the remaining work and release gates.
- `data/raw/`, `data/scripts/`, `data/safety_notes/`, `data/packs/`: ignored source data, preparatory import/build scripts, future reviewed safety notes and SQLite packs. See `docs/DATA_PACKS.md`.
- `training/eval/` and `training/data_sources.py`: optional held-out evaluation helpers, retained for the safety release gate. Training and its data are external; the old draft generator and its templates have been removed. See `docs/EVALUATION.md`.
- `android/`: the app, model download worker, conservative fallback router and JNI benchmark runtime; retrieval, live-data, pack and map modules are placeholders. See `docs/ARCHITECTURE.md`.
- `tests/`: the setup checker and host-side structural tests. The benchmark also has Kotlin unit tests under `android/app/src/test/`.

Empty folders contain `.gitkeep` markers so Git can track them. Downloaded raw data, generated packs, model files, build outputs, local configuration and common key files are ignored; check `git status` before any commit and never commit credentials. `local.properties` is local-only, not encrypted.

The original PDFs in `docs/` are the requirements source of truth. `docs/DECISIONS.md` records the user's resolution of the unsafe illustrative training example; `TO_VERIFY.md` and `LICENCES.md` record outstanding verification and initial licence information; `BACKLOG.md` is currently empty. Base-model licence compatibility and travel-data attribution are not yet verified.

## Configure the in-app model download

The starting screen downloads directly within the app. It does not open a browser. It remains disabled until you publish a compatible model and configure its immutable file URL, SHA-256 and size. The app uses Android WorkManager to keep a user-started download running and installs it only after size, GGUF header and SHA-256 checks. A checksum proves the file matches your supplied metadata, not that its content, licence or behavior is safe. Interrupted downloads attempt HTTP range resume where supported; this has not been tested on a device.

1. Publish a **public** model file in your Hugging Face repository and note the 40-character commit hash, the file's lowercase SHA-256 and its size in bytes. No access token is included in the app. Gated/private models are not supported.
2. In `android/local.properties`, keep the existing `sdk.dir` line and add the following **after replacing every example value with your own**:

   ```properties
   model.url=https://huggingface.co/OWNER/REPOSITORY/resolve/COMMIT_HASH/model.gguf
   model.sha256=YOUR_64_CHARACTER_LOWERCASE_SHA256
   model.sizeBytes=YOUR_FILE_SIZE_IN_BYTES
   ```

   The URL must be HTTPS on `huggingface.co`, use a 40-character lowercase commit hash rather than `main`, have a `.gguf` path and contain no token or query. Size must be 1–800,000,000 bytes. Download redirects are followed internally only to trusted Hugging Face HTTPS domains; the UI never redirects users to a website. `local.properties` is ignored by Git. The model URL, checksum and size are compiled into the APK and are **public**, so never put credentials in them.
3. Run the Android build commands below. With correct metadata and a network connection, tap **Download model** on the first screen; the app requests notification permission on Android 13+, displays progress and checks the file before showing it as installed. The download may continue even if notifications are denied; its notification may not be visible in the notification drawer. Without metadata, it displays an explicit not-configured message. Without network or space, it reports a failure and allows retry. These are intended behaviors, not device-tested results.

The downloaded file is not yet connected to chat. An opt-in online OpenFreeMap preview and locally saved user pins are included in alpha.3. Offline maps, region pack installation, real retrieval, model streaming, location and live weather are still unimplemented. See `docs/ARCHITECTURE.md` for current boundaries and remaining work, and `docs/LLM_DEPLOYMENT.md` for model configuration and the disabled inference pipeline.

## Build the app and test the Phase 1 benchmark

**Gradle** is Android's build system; the included Gradle wrapper downloads the pinned Gradle version automatically, so you do not need to install Gradle separately. **JNI** is the bridge between Kotlin and the native llama.cpp code. The first build needs internet to download build dependencies and a verified, pinned llama.cpp source archive; inference itself is offline.

1. Complete the setup checks above. In Android Studio's SDK Manager, install **Android SDK Platform 35**, **Android SDK Build-Tools 35**, **Android SDK Platform-Tools**, **NDK 27.0.12077973**, and **CMake 3.22.1**. Use the SDK Tools tab and **Show Package Details** for exact NDK and CMake versions. Accept the displayed SDK licences.
2. From the repository root, run on Linux or macOS:

   ```sh
   python3 tools/get_sherpa_runtime.py
   cd android
   ./gradlew :app:testDebugUnitTest :app:assembleDebug
   cd ..
   ```

   On Windows PowerShell:

   ```powershell
   cd android
   .\gradlew.bat :app:testDebugUnitTest :app:assembleDebug
   cd ..
   ```

   If successful, expect `BUILD SUCCESSFUL` and `android/app/build/outputs/apk/debug/app-debug.apk`. This command downloads build tools and libraries on the first run and may take a long time. This command could not run in the local sandbox because its Android build dependencies are unavailable. GitHub Actions successfully ran it for alpha commit `468cfbb`; this does not verify installation or behavior on a phone.
3. Get the candidate 4-bit file `gemma-3-1b-it-qat-Q4_0.gguf` from <https://huggingface.co/ggml-org/gemma-3-1b-it-qat-GGUF>. Read and comply with the repository and [Gemma terms](https://ai.google.dev/gemma/terms) before using it. Download the file to the phone using the phone browser or transfer it with a USB file transfer. Check that it is at most 800,000,000 bytes; do not commit it to Git. Model provenance, integrity and permission to distribute it remain to be verified before release.
4. On a real arm64 phone with 6 GB RAM and Android 10 or later, enable Developer Options and USB debugging using <https://developer.android.com/studio/debug/dev-options>. In Android Studio choose **Open**, select the repository's `android` folder, wait for Gradle sync, connect the phone, select it in the device selector, and click **Run**. Confirm the USB debugging prompt on the phone if shown. Alternatively install the debug APK using the SDK Platform-Tools after configuring `adb` on your PATH.
5. Open the app, tap **Explore for now**, open **Settings** and **Open developer benchmark**, then tap **Choose GGUF model and run**, and select the downloaded file. Allow enough free space for a second temporary copy (about 800 MB) plus the app and model. Expect generated text about the sky followed by first-token time, tokens per second, token count and sampled PSS. This output is **not travel advice**. Turn on airplane mode after installation and model transfer if checking that the benchmark itself is offline.
6. Record the phone model, Android version, installed RAM, exact model file and size, response, first-token time, throughput and PSS in `docs/RUNTIME_DECISION.md`. Use an independent stopwatch or profiler to check when the first token actually appears on screen; the app's native timer excludes loading, copying and UI rendering. A sampled PSS maximum can miss brief peaks, so verify memory with a device profiler. Targets are under 3 seconds to first token, at least 8 tokens/s and less than 2.5 GB while generating. Do not mark the gate passed from unmeasured or simulated results.

If the app shows a failure, check model format and size, free storage, the arm64 device and the Gradle/Android Studio output. A failure is not a model performance result. The benchmark deletes its temporary private model copy after a run; the original file you selected remains on the phone.

## Phase status

Phase 0 has not been checked on the owner's machine. The Android debug APK and Kotlin unit tests built successfully on GitHub Actions for alpha commit `468cfbb`; actual model inference, installation and phone measurements remain unverified. See `docs/RUNTIME_DECISION.md` for the exact gate and limitations. A real 6 GB phone test is required before the runtime can be accepted. Preparatory data-pack tools exist, but there are no verified real inputs or completed region packs; see `docs/DATA_PACKS.md`. Model training is now external. Optional evaluation helpers remain, but no real training examples, model, held-out questions or scores have been generated or reviewed here. No model or dataset has been committed. The GitHub Actions alpha workflow builds a debug-signed test APK only if the Android build and tests succeed; that APK is not a production-signed release.

## Alpha preview

The latest branch can build an **alpha.5 CI test artifact** with detailed model and app settings and the experimental Hindi voice pipeline. It is not a cleared public release: review the GPL runtime obligations and the Hindi voice dataset’s non-commercial licence in `docs/ALPHA_05_BUILD_NOTES.md` and `docs/LICENCES.md` first. The prior public release is alpha.3.

[Download the debug-only alpha.3 prerelease](https://github.com/Sarthak-Dhiman151/GhumiGhumi/releases/tag/v0.3.0-alpha.3). It is an interface and voice preview, **not** a working offline guide. Read the release notes before installing; never rely on it for travel or emergencies. Debug signing keys can differ between builds: uninstalling an older app deletes its locally saved pins and settings.

### Model choices (experimental)

The startup screen and Settings offer three user-selected, in-app model downloads; see `docs/MODEL_CATALOG.md` for sizes, licences, the SRS exception, and current limitations. A selected model can run a fixed local compatibility test or an opt-in, debug-only ungrounded text and Hindi voice preview; see `docs/ALPHA_CHAT.md`. Grounded travel generation remains disabled pending the evidence and safety gates. Real model and phone testing remains outstanding.
