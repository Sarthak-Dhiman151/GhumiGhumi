#!/usr/bin/env python3
"""Report whether the Phase 0 tools are available on this machine."""
from __future__ import annotations

import argparse
import os
from pathlib import Path
import re
import shutil
import subprocess
import sys


def command_output(command: list[str]) -> str | None:
    """Return a command's combined output, or None if it cannot run."""
    try:
        result = subprocess.run(command, capture_output=True, text=True, timeout=10, check=False)
    except (OSError, subprocess.TimeoutExpired):
        return None
    return (result.stdout + result.stderr).strip() if result.returncode == 0 else None


def java_major(output: str | None) -> int | None:
    if not output:
        return None
    match = re.search(r'(?:version\s+"|javac\s+)(\d+)', output)
    if not match:
        return None
    major = int(match.group(1))
    if major == 1:  # Legacy Java reports versions such as 1.8.
        legacy = re.search(r'1\.(\d+)', output)
        return int(legacy.group(1)) if legacy else None
    return major


def studio_executable(path: Path) -> Path | None:
    """Recognize the launcher itself or a standard Studio installation directory."""
    if path.is_file():
        return path if path.name in ('studio', 'studio.sh', 'studio64.exe') else None
    candidates = [
        path / 'bin' / 'studio.sh', path / 'bin' / 'studio64.exe',
        path / 'Contents' / 'MacOS' / 'studio',
    ]
    return next((candidate for candidate in candidates if candidate.is_file()), None)


def find_studio(explicit: str | None) -> Path | None:
    if explicit:
        return studio_executable(Path(explicit).expanduser())
    for command in ('studio', 'studio.sh', 'studio64.exe'):
        location = shutil.which(command)
        if location:
            return Path(location)
    home = Path.home()
    candidates = [
        Path('/opt/android-studio'), Path('/usr/local/android-studio'),
        Path('/Applications/Android Studio.app'), home / 'Applications/Android Studio.app',
        Path(os.environ.get('PROGRAMFILES', 'C:/Program Files')) / 'Android/Android Studio',
        Path(os.environ.get('LOCALAPPDATA', str(home))) / 'Programs/Android Studio',
    ]
    candidates.extend((home / '.local/share/JetBrains/Toolbox/apps').glob('**/android-studio'))
    return next((found for candidate in candidates if (found := studio_executable(candidate))), None)


def find_sdk(explicit: str | None) -> Path | None:
    candidates = ([Path(explicit).expanduser()] if explicit else [
        Path(value).expanduser() for value in (os.environ.get('ANDROID_HOME'), os.environ.get('ANDROID_SDK_ROOT')) if value
    ] + [Path.home() / 'Android/Sdk', Path.home() / 'Library/Android/sdk',
         Path(os.environ.get('LOCALAPPDATA', str(Path.home()))) / 'Android/Sdk'])
    return next((candidate for candidate in candidates if candidate.is_dir()), None)


def find_ndks(sdk: Path | None) -> list[Path]:
    if sdk is None:
        return []
    directory = sdk / 'ndk'
    candidates = list(directory.iterdir()) if directory.is_dir() else []
    candidates.append(sdk / 'ndk-bundle')
    return sorted(path for path in candidates if path.is_dir()
                  and (path / 'source.properties').is_file()
                  and ((path / 'ndk-build').is_file() or (path / 'ndk-build.cmd').is_file()))


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--studio-path', help='Android Studio installation directory or launcher')
    parser.add_argument('--sdk-path', help='Android SDK directory shown in Android Studio')
    args = parser.parse_args()

    checks: list[tuple[str, bool, str]] = []
    version = '.'.join(map(str, sys.version_info[:3]))
    checks.append(('Python 3.10+', sys.version_info >= (3, 10), version))
    git = command_output(['git', '--version'])
    checks.append(('Git', git is not None, git or 'not found or failed'))
    java = command_output(['java', '-version'])
    javac = command_output(['javac', '-version'])
    java_ok = java_major(java) == 17 and java_major(javac) == 17
    checks.append(('JDK 17 (java and javac)', java_ok,
                   f"java: {java.splitlines()[0] if java else 'not found or failed'}; "
                   f"javac: {javac.splitlines()[0] if javac else 'not found or failed'}"))
    studio = find_studio(args.studio_path)
    checks.append(('Android Studio', studio is not None, str(studio) if studio else 'not found; use --studio-path if installed elsewhere'))
    sdk = find_sdk(args.sdk_path)
    checks.append(('Android SDK', sdk is not None, str(sdk) if sdk else 'not found; use --sdk-path if installed elsewhere'))
    ndks = find_ndks(sdk)
    checks.append(('Android NDK', bool(ndks), ', '.join(str(path) for path in ndks) if ndks else 'not found in the selected SDK'))

    for name, ok, detail in checks:
        print(f"{'OK' if ok else 'MISSING'}: {name} — {detail}")
    missing = sum(not ok for _, ok, _ in checks)
    print(f'Result: {missing} check(s) need attention.' if missing else 'Result: all Phase 0 tool checks passed.')
    return 1 if missing else 0


if __name__ == '__main__':
    sys.exit(main())
