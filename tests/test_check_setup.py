"""Unit tests for the Phase 0 environment checker."""
import tempfile
from pathlib import Path
import unittest
from unittest.mock import patch

from check_setup import find_ndks, find_sdk, java_major, studio_executable


class SetupChecksTest(unittest.TestCase):
    def test_java_versions(self) -> None:
        for output, expected in [
            ('openjdk version "17.0.12" 2024-07-16', 17),
            ('java version "1.8.0_401"', 8),
            ('javac 17.0.12', 17), ('javac 21', 21), ('bad output', None), (None, None),
        ]:
            with self.subTest(output=output):
                self.assertEqual(java_major(output), expected)

    def test_ndk_requires_metadata_and_build_tool(self) -> None:
        with tempfile.TemporaryDirectory() as root:
            sdk = Path(root)
            ndk = sdk / 'ndk' / '27.0'
            ndk.mkdir(parents=True)
            self.assertEqual(find_ndks(sdk), [])
            (ndk / 'source.properties').write_text('Pkg.Revision = 27.0\n')
            self.assertEqual(find_ndks(sdk), [])
            (ndk / 'ndk-build').touch()
            self.assertEqual(find_ndks(sdk), [ndk])
            self.assertEqual(find_ndks(None), [])

    def test_windows_ndk_and_explicit_sdk(self) -> None:
        with tempfile.TemporaryDirectory() as root:
            sdk = Path(root)
            ndk = sdk / 'ndk' / '26.0'
            ndk.mkdir(parents=True)
            (ndk / 'source.properties').touch()
            (ndk / 'ndk-build.cmd').touch()
            self.assertEqual(find_ndks(sdk), [ndk])
            self.assertEqual(find_sdk(root), sdk)
            self.assertIsNone(find_sdk(str(sdk / 'missing')))

    def test_studio_launcher(self) -> None:
        with tempfile.TemporaryDirectory() as root:
            studio = Path(root)
            self.assertIsNone(studio_executable(studio))
            launcher = studio / 'bin' / 'studio.sh'
            launcher.parent.mkdir()
            launcher.touch()
            self.assertEqual(studio_executable(studio), launcher)
            self.assertEqual(studio_executable(launcher), launcher)
            unrelated = studio / 'other-file'
            unrelated.touch()
            self.assertIsNone(studio_executable(unrelated))


if __name__ == '__main__':
    unittest.main()
