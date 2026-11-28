# Himalayan travel guide — Phase 0

This project is planned as an offline-first Android travel guide for Kullu-Manali, Shimla and Rishikesh. Phase 0 is a repository skeleton only: **there is no Android app, model, region pack, build, APK or field-test result yet**. Work stops after each phase until the owner approves the next one.

## The terms used here

- **Git** tracks changes to project files. A repository is the project folder together with its change history.
- **Python** runs the data and setup scripts. Use Python 3.10 or newer.
- **Android Studio** is the Android development application. The **Android SDK** supplies Android build tools; the **NDK** supplies native-code tools needed later for the model runtime.
- A **JDK** provides the Java tools Android builds need. This project checks for JDK 17; Android Studio's own runtime does not necessarily put JDK 17 on your terminal's PATH.
- An **SLM** is a small language model that generates text. Later, it will run on the phone; no model has been selected or tested yet.
- **SQLite** stores data in a local file, and **FTS5** is its full-text search feature. A region pack will contain a local database and offline map tiles; none is available yet.
- **arm64** is a phone processor architecture. The planned app targets arm64 phones running Android 10 or newer.

## Before running commands

Open a terminal **in the root of this repository** (the folder containing this README). In Android Studio, open this folder only after it is available on your machine; Phase 0 does not have an Android project to import yet. If working in Arena, use the repository terminal provided with this session.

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
5. **NDK:** In that Android SDK window, select the **SDK Tools** tab, tick **NDK (Side by side)**, click **Apply**, accept any licence prompts and wait for installation. The exact NDK version for the Android build will be selected and checked in Phase 1; this check only confirms an NDK installation is present.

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

The unit tests should end with `Ran 4 tests` and `OK`; their runtime varies. If Studio or the SDK is installed in a nonstandard location, pass the paths printed by Studio (substitute your real paths and keep the quotes):

```sh
python3 tests/check_setup.py --studio-path "/path/to/android-studio" --sdk-path "/path/to/Android/Sdk"
```

On Windows use the same arguments with `py -3 tests/check_setup.py` and Windows paths. `python3 tests/check_setup.py --help` (or `py -3 tests/check_setup.py --help` on Windows) lists the options. If a check still fails, share the complete output; do not include passwords or keys.

## Project folders

- `docs/`: original MVP Spec, PRD and SRS PDFs, plus the decision log and initially empty tracking files.
- `data/raw/`, `data/scripts/`, `data/safety_notes/`, `data/packs/`: future source data, import/build scripts, reviewed safety notes and SQLite packs.
- `training/`, `training/eval/`: future training and evaluation code and records.
- `android/`: future app, runtime, retrieval, routing, live-data, pack and map modules.
- `tests/`: the Phase 0 setup checker and its unit tests; later phases add their tests here.

Empty folders contain `.gitkeep` markers so Git can track them. Downloaded raw data, generated packs, model files, build outputs, local configuration and common key files are ignored; check `git status` before any commit and never commit credentials. `local.properties` is local-only, not encrypted.

The original PDFs in `docs/` are the requirements source of truth. `docs/DECISIONS.md` records the user's resolution of the unsafe illustrative training example; `TO_VERIFY.md`, `LICENCES.md` and `BACKLOG.md` start empty and must be populated as their relevant work is done. Base-model licensing and source attribution are not yet verified.

## Phase status and next step

Phase 0 acceptance requires the setup steps to pass **on the owner's machine**; it has not yet been checked there. There are no build or app-run commands yet. After the owner shares the checker and test output and approves Phase 1, the next gate is a real-phone model runtime test; do not claim performance results until measured.
