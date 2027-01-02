"""Static checks for the internal Kotlin installer; not execution or device testing."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[1]
JAVA = ROOT / 'android/app/src/main/java/org/ghumighumi/app'


class PackInstallerContractTest(unittest.TestCase):
    def test_installer_keeps_untrusted_pack_out_of_app_flows(self) -> None:
        installer = (JAVA / 'RegionPackInstaller.kt').read_text()
        self.assertIn('enum class RegionPackArea', installer)
        self.assertIn('MAX_PACK_BYTES = 100_000_000L', installer)
        self.assertIn('File.createTempFile(".pack-", ".stage", directory)', installer)
        self.assertIn('StandardCopyOption.ATOMIC_MOVE', installer)
        self.assertIn('StandardCopyOption.REPLACE_EXISTING', installer)
        self.assertIn('private val lease = Any()', installer)
        self.assertIn('staged?.delete()', installer)
        self.assertIn('checkCancelled()', installer)
        self.assertLess(installer.index('if (!validate(temporary, area))'), installer.index('moveAtomically(temporary'))
        self.assertLess(installer.index('afterValidation.digest()'), installer.index('moveAtomically(temporary'))
        for name in ('MainActivity.kt', 'ChatScreen.kt', 'ExploreScreens.kt', 'InferenceService.kt'):
            self.assertNotIn('RegionPackInstaller', (JAVA / name).read_text())
        self.assertIn('const val TRAVEL_GENERATION_ENABLED = false', (JAVA / 'InferencePolicy.kt').read_text())

    def test_device_and_unit_test_sources_exist(self) -> None:
        unit = ROOT / 'android/app/src/test/java/org/ghumighumi/app/RegionPackInstallerTest.kt'
        device = ROOT / 'android/app/src/androidTest/java/org/ghumighumi/app/RegionPackInstallerDeviceTest.kt'
        self.assertTrue(unit.is_file())
        self.assertTrue(device.is_file())
        self.assertIn('cancellationPropagatesAndCleansStage', unit.read_text())
        self.assertIn('syntheticStageCanBeReadBySQLiteAndReplacedAtomically', device.read_text())


if __name__ == '__main__':
    unittest.main()
