# GhumiGhumi

GhumiGhumi is an **offline-first Android travel guide in alpha development**, intended for Kullu–Manali, Shimla and Rishikesh. The current app is a preview, not a complete or safety-tested guide.

> **Do not rely on this alpha for travel, road, weather, medical or emergency decisions.** Experimental model responses are unverified; emergency and current-information keyword checks are incomplete. Reviewed regional data, grounded answers, offline map packs and release testing are still missing.

## What is available

| Area | Current state |
| --- | --- |
| Setup | A skippable introduction and optional in-app model and voice downloads. Downloads require internet and are not bundled. |
| Chat | Fixed local fallback responses by default. A separate, explicit opt-in enables ungrounded on-device model chat in debug builds; each generated answer is labelled unverified. |
| Voice | Optional Hindi-only, half-duplex preview using IndicConformer and Piper via sherpa-onnx. It requires an approximately 205 MB voice download and microphone permission. English and Hinglish speech are not supported. |
| Map | Optional, consented online OpenFreeMap preview with locally saved user pins. Offline tiles and verified regional packs are not available. |
| Safety | A dialer shortcut and limited local keyword checks; these checks are not a reliable emergency service. |
| Settings | English, Hindi and Hinglish interface text, appearance options, model selection, downloads and a model compatibility test. |

The catalogue offers Qwen3 0.6B Q8, Gemma 3 1B UD-IQ1_S and Bharat Tiny Q4_K_M. The selected file is downloaded inside the app and checked against pinned size, GGUF header and SHA-256 before selection. See [model catalogue](docs/MODEL_CATALOG.md) for sizes, sources, licensing and the approved model-spec exception. A successful checksum or compatibility test does not prove an answer is safe or correct.

**Device status:** builds and automated tests are not proof that downloads, model inference, voice recognition, playback or performance work on a phone. Those paths still need real-device verification; see [alpha chat](docs/ALPHA_CHAT.md), [voice](docs/VOICE.md) and [items to verify](docs/TO_VERIFY.md).

## Try the debug preview

1. Open the repository's [Android alpha workflow runs](https://github.com/Sarthak-Dhiman151/GhumiGhumi/actions/workflows/android-alpha.yml), select a successful run for the commit you want, and download its **ghumighumi-alpha-debug** artifact. GitHub may require you to sign in; artifacts expire. The APK is debug-signed, not a production release. The current test-build version is `0.3.0-alpha06`; public distribution remains blocked by unresolved licence obligations.
2. Install the APK on a compatible **arm64 Android 10+** device. An upgrade from a build signed with a different debug key may require uninstalling the old app; uninstalling deletes its local settings and saved pins.
3. Complete or skip the introduction. In setup or **Settings → Models & packs**, optionally download and select a model. To try generated answers, open **Chat**, enable experimental chat and accept the warning separately.
4. For Hindi voice, tap the microphone in Chat, download the voice pack if needed, and grant microphone permission. Without experimental chat, voice uses limited fixed local responses.
5. To change the appearance, open the navigation menu, choose **Settings → App → Theme**, then choose **System**, **Light** or **Dark**. System follows the device setting; your choice is saved.

The repository also has an older [alpha.3 public prerelease](https://github.com/Sarthak-Dhiman151/GhumiGhumi/releases/tag/v0.3.0-alpha.3); it does not represent the latest branch. Review [licensing](docs/LICENCES.md) and [voice licensing](docs/VOICE.md) before distributing any build. In particular, the Piper voice dataset is marked non-commercial, and runtime distribution obligations remain under review.

## Build and test

These commands are for a developer computer, not an in-app download. Start in the repository root—the folder containing this README.

### 1. Install and check tools

Install [Git](https://git-scm.com/install/), [Python 3.10 or newer](https://www.python.org/downloads/), [JDK 17](https://adoptium.net/temurin/releases/?version=17) and [Android Studio](https://developer.android.com/studio/install). In Android Studio's **SDK Manager**, install Android SDK Platform 35, Build-Tools 35.0.0, NDK 27.0.12077973 and CMake 3.22.1. Accept the SDK licences. Internet and free disk space are needed for dependencies.

On Linux or macOS, run:

```sh
python3 --version
git --version
java -version
javac -version
python3 tests/check_setup.py
```

On Windows PowerShell, use `py -3` in place of `python3`:

```powershell
py -3 --version
git --version
java -version
javac -version
py -3 tests/check_setup.py
```

Expect Python 3.10+, Git, JDK 17 for both Java commands, and `OK` lines from the setup checker. A `MISSING` line or nonzero exit means a tool or path needs attention; run `python3 tests/check_setup.py --help` (or `py -3 ...`) for path options. The checker detects tools, not a successful build. Open the `android` folder in Android Studio so it can locate the SDK; `android/local.properties` is machine-local and ignored by Git.

### 2. Run the host tests

```sh
python3 -m unittest discover -s tests -p 'test_*.py' -v
```

On Windows use `py -3` instead of `python3`. Expect a test count followed by `OK`. These tests include structural checks; they do not run the app or prove on-device behavior.

### 3. Install the speech runtime and build

The following downloads a pinned, checksum-verified sherpa-onnx Android runtime into ignored `android/app/libs/`. It **does not download speech models**. The Android native build also fetches a pinned llama.cpp source snapshot. Read [voice build and licensing](docs/VOICE.md) before distributing the resulting APK.

Linux/macOS:

```sh
python3 tools/get_sherpa_runtime.py
cd android
./gradlew --no-daemon --console=plain :llm:testDebugUnitTest :app:testDebugUnitTest :app:assembleDebug
```

Windows PowerShell:

```powershell
py -3 tools/get_sherpa_runtime.py
Set-Location android
.\gradlew.bat --no-daemon --console=plain :llm:testDebugUnitTest :app:testDebugUnitTest :app:assembleDebug
```

Expect Gradle to finish with `BUILD SUCCESSFUL`. The debug APK is at `android/app/build/outputs/apk/debug/app-debug.apk` relative to the repository root. Open `android/` in Android Studio to run it on a device. If a build fails, check JDK/SDK versions, SDK licences, network access and the full Gradle error; never post credentials or private configuration.

The three built-in catalogue choices do **not** require configuring a model URL in `local.properties`. An older separate, optional build-time model configuration remains documented in [LLM deployment](docs/LLM_DEPLOYMENT.md); its public metadata is compiled into the APK and must never contain secrets. Downloading a catalogue model still requires the user's action in the app.

## Project map

- `android/app/` — Compose screens, onboarding, chat routing, foreground services, WorkManager downloads, map and voice integration; tests under `src/test/`.
- `android/llm/` — JNI bridge and pinned llama.cpp integration, with native-session tests.
- `docs/` — original [MVP specification](docs/MVP_SPEC.pdf), [PRD](docs/PRD.pdf), [SRS](docs/SRS.pdf), decisions and release evidence.
- `data/` — preparatory pack tools and ignored raw data/packs; no verified production region pack is included.
- `training/eval/` — retained evaluation helpers; model training is external to this repository.
- `tests/` — host-side Python checks and fixtures. `tools/` contains build setup utilities.
- [agent.md](agent.md) — practical instructions and project guardrails for coding agents.

The original PDFs remain the requirements source of truth. Approved exceptions for the named catalogue models and debug-only ungrounded chat are recorded in [decisions](docs/DECISIONS.md); they do not waive the original production safety and release gates. For remaining work, see [release roadmap](docs/RELEASE_ROADMAP.md), [data packs](docs/DATA_PACKS.md), [evaluation](docs/EVALUATION.md) and [licences](docs/LICENCES.md). Some older roadmap entries describe prior stages; prefer the current code and explicit decisions when reading historical notes.
