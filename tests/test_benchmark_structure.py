"""Check translated app resources and basic manifest privacy settings."""
from pathlib import Path
import re
import unittest
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
RES = ROOT / 'android/app/src/main/res'


class BenchmarkStructureTest(unittest.TestCase):
    def test_all_languages_have_the_same_string_names(self) -> None:
        sets = []
        for directory in ('values', 'values-hi', 'values-b+hi+Latn'):
            root = ET.parse(RES / directory / 'strings.xml').getroot()
            names = [item.attrib['name'] for item in root.findall('string')]
            self.assertEqual(len(names), len(set(names)), directory)
            sets.append(set(names))
        self.assertEqual(sets[0], sets[1])
        self.assertEqual(sets[0], sets[2])

    def test_translations_preserve_format_arguments(self) -> None:
        formats = []
        for directory in ('values', 'values-hi', 'values-b+hi+Latn'):
            root = ET.parse(RES / directory / 'strings.xml').getroot()
            formats.append({item.attrib['name']: sorted(re.findall(r'%\d+\$[.\d]*[a-zA-Z]', item.text or ''))
                            for item in root.findall('string')})
        self.assertEqual(formats[0], formats[1])
        self.assertEqual(formats[0], formats[2])

    def test_manifest_permits_downloads_without_location(self) -> None:
        manifest = ET.parse(ROOT / 'android/app/src/main/AndroidManifest.xml').getroot()
        attr = '{http://schemas.android.com/apk/res/android}name'
        permissions = {item.attrib[attr] for item in manifest.findall('uses-permission')}
        self.assertIn('android.permission.INTERNET', permissions)
        self.assertEqual(manifest.find('application').attrib['{http://schemas.android.com/apk/res/android}usesCleartextTraffic'], 'false')
        self.assertNotIn('android.permission.ACCESS_FINE_LOCATION', permissions)
        self.assertIn('android.permission.FOREGROUND_SERVICE', permissions)


if __name__ == '__main__':
    unittest.main()
