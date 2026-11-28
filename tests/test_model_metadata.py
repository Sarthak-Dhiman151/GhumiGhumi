"""Public model deployment metadata checks; fixtures are not real models."""
from pathlib import Path
import hashlib
import importlib.util
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[1]
spec = importlib.util.spec_from_file_location('model_metadata', ROOT / 'tools/model_metadata.py')
module = importlib.util.module_from_spec(spec)
spec.loader.exec_module(module)


class ModelMetadataTest(unittest.TestCase):
    def test_valid_pinned_public_url_and_hash(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            file = Path(tmp) / 'model.gguf'
            file.write_bytes(b'GGUFsynthetic')
            size, digest = module.metadata(file, 'https://huggingface.co/user/model/resolve/' + 'a' * 40 + '/model.gguf')
            self.assertEqual(size, 13)
            self.assertEqual(digest, hashlib.sha256(file.read_bytes()).hexdigest())

    def test_invalid_urls_rejected(self) -> None:
        base = 'https://huggingface.co/user/model/resolve/' + 'a' * 40 + '/model.gguf'
        for url in (base.replace('https:', 'http:'), base.replace('huggingface.co', 'bad.example'),
                    base.replace('a' * 40, 'main'), base + '?token=secret', base.replace('https://', 'https://name@'), base + '\n', base.replace('https://', 'https://@')):
            with self.subTest(url=url), self.assertRaises(ValueError):
                module.validate_url(url)

    def test_bad_magic_rejected(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            file = Path(tmp) / 'model.gguf'
            file.write_bytes(b'not model')
            with self.assertRaises(ValueError):
                module.metadata(file, 'https://huggingface.co/user/model/resolve/' + 'a' * 40 + '/model.gguf')
