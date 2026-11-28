"""Test Colab input guards and notebook syntax using explicitly synthetic fixtures."""
from __future__ import annotations

import ast
import csv
import json
from pathlib import Path
import subprocess
import sys
import tempfile
import unittest
import zipfile

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / 'training' / 'eval'))
sys.path.insert(0, str(ROOT / 'training'))
import bundle_for_colab  # noqa: E402
import create_questions  # noqa: E402
import data_sources  # noqa: E402
import eval_common  # noqa: E402
import example_builder  # noqa: E402
import pack_common  # noqa: E402
import question_review  # noqa: E402
import review_queue  # noqa: E402
import runtime_gate  # noqa: E402
from test_training_data import make_pack  # noqa: E402


def approve_csv(path: Path, columns: list[str]) -> None:
    with path.open(encoding='utf-8', newline='') as stream:
        rows = list(csv.DictReader(stream))
    for row in rows:
        for column in columns:
            row[column] = 'yes'  # Synthetic test approval, not a real human review.
    with path.open('w', encoding='utf-8', newline='') as stream:
        writer = csv.DictWriter(stream, fieldnames=list(rows[0]))
        writer.writeheader()
        writer.writerows(rows)


class ColabBundleTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls) -> None:
        cls.temp = tempfile.TemporaryDirectory()
        root = Path(cls.temp.name)
        cls.root = root
        cls.packs = []
        for index, area in enumerate(('Kullu-Manali', 'Shimla', 'Rishikesh')):
            path = root / f'fixture-{index}.sqlite'
            make_pack(path, area)
            cls.packs.append(path)
        packs = data_sources.load_packs(cls.packs)
        examples = example_builder.build_drafts(packs)
        cls.draft = root / 'draft.jsonl'
        cls.draft.write_text(''.join(json.dumps(row, ensure_ascii=False) + '\n' for row in examples), encoding='utf-8')
        cls.review = root / 'review.csv'
        review_queue.write_review(cls.review, examples)
        approve_csv(cls.review, ['approved'])
        cls.train = root / 'train.jsonl'
        cls.train.write_text(''.join(json.dumps({'messages': row['messages']}, ensure_ascii=False) + '\n' for row in examples), encoding='utf-8')
        questions = create_questions.create(packs, eval_common.train_questions(cls.train))
        cls.questions = root / 'questions.jsonl'
        cls.questions.write_text(''.join(json.dumps(row, ensure_ascii=False) + '\n' for row in questions), encoding='utf-8')
        cls.question_review = root / 'question-review.csv'
        cls.question_review.write_bytes(question_review.make_csv(questions))
        approve_csv(cls.question_review, ['valid', 'independent'])
        cls.gate = root / 'runtime-gate.json'
        # Explicitly synthetic numbers: these do not represent a real phone or measurement.
        cls.fake_gate = {'device_model': 'synthetic fixture', 'android_version': 10, 'ram_gb': 6,
                         'abi': 'arm64-v8a', 'runtime': 'llama.cpp', 'base_model': 'gemma-3-1b-it-qat',
                         'model_sha256': 'a' * 64, 'model_size_bytes': 720000000, 'quantization': 'Q4_0',
                         'measured_on': pack_common.utc_today().isoformat(), 'real_phone': True,
                         'first_visible_token_seconds': 2.9, 'tokens_per_second': 8.0, 'peak_pss_bytes': 2000000000}
        cls.gate.write_text(json.dumps(cls.fake_gate))

    @classmethod
    def tearDownClass(cls) -> None:
        cls.temp.cleanup()

    def test_new_runtime_template_contains_no_fabricated_measurements(self) -> None:
        with tempfile.TemporaryDirectory() as directory:
            output = Path(directory) / 'gate.json'
            command = [sys.executable, str(ROOT / 'training/create_runtime_gate_template.py'), '--output', str(output)]
            run = subprocess.run(command, text=True, capture_output=True, check=False)
            self.assertEqual(run.returncode, 0, run.stderr)
            template = json.loads(output.read_text())
            self.assertIsNone(template['first_visible_token_seconds'])
            self.assertIsNone(template['tokens_per_second'])
            with self.assertRaises(ValueError):
                runtime_gate.validate_runtime_gate(output)
            self.assertNotEqual(subprocess.run(command, text=True, capture_output=True, check=False).returncode, 0)

    def test_real_phone_thresholds_are_required(self) -> None:
        runtime_gate.validate_runtime_gate(self.gate)
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / 'gate.json'
            for field, value in [('first_visible_token_seconds', 3), ('tokens_per_second', 7.9),
                                 ('peak_pss_bytes', 2500000000), ('real_phone', False), ('ram_gb', 8)]:
                with self.subTest(field=field):
                    path.write_text(json.dumps({**self.fake_gate, field: value}))
                    with self.assertRaises(ValueError):
                        runtime_gate.validate_runtime_gate(path)

    def test_bundle_contains_only_selected_files_and_does_not_overwrite(self) -> None:
        with tempfile.TemporaryDirectory() as directory:
            output = Path(directory) / 'bundle.zip'
            command = [sys.executable, str(ROOT / 'training/bundle_for_colab.py')]
            for path in self.packs:
                command += ['--pack', str(path)]
            command += ['--draft', str(self.draft), '--review', str(self.review), '--train', str(self.train),
                        '--questions', str(self.questions), '--question-review', str(self.question_review),
                        '--runtime-gate', str(self.gate), '--output', str(output)]
            result = subprocess.run(command, capture_output=True, text=True, check=False)
            self.assertEqual(result.returncode, 0, result.stderr)
            with zipfile.ZipFile(output) as archive:
                names = archive.namelist()
                self.assertIn('inputs/train.jsonl', names)
                self.assertIn('inputs/pack-Shimla.sqlite', names)
                self.assertIn('training/bundle_for_colab.py', names)
                self.assertFalse(any('.git/' in name or name.endswith(('.gguf', '.key')) for name in names))
            before = output.read_bytes()
            self.assertNotEqual(subprocess.run(command, capture_output=True, text=True, check=False).returncode, 0)
            self.assertEqual(output.read_bytes(), before)

    def test_notebook_input_guards_run_on_synthetic_bundle(self) -> None:
        with tempfile.TemporaryDirectory() as directory:
            output = Path(directory) / 'colab-input.zip'
            command = [sys.executable, str(ROOT / 'training/bundle_for_colab.py')]
            for path in self.packs:
                command += ['--pack', str(path)]
            command += ['--draft', str(self.draft), '--review', str(self.review), '--train', str(self.train),
                        '--questions', str(self.questions), '--question-review', str(self.question_review),
                        '--runtime-gate', str(self.gate), '--output', str(output)]
            result = subprocess.run(command, capture_output=True, text=True, check=False)
            self.assertEqual(result.returncode, 0, result.stderr)
            # A fresh Python process mocks Colab upload; no GPU, model or real review is involved.
            script = '''import json, sys, types
from pathlib import Path
google = types.ModuleType("google")
colab = types.ModuleType("google.colab")
colab.files = types.SimpleNamespace(upload=lambda: {"colab-input.zip": Path(sys.argv[2]).read_bytes()})
google.colab = colab
sys.modules["google"] = google
sys.modules["google.colab"] = colab
nb = json.loads(Path(sys.argv[1]).read_text())
cells = [c for c in nb["cells"] if c["cell_type"] == "code"]
namespace = {}
for c in cells[:2]: exec("".join(c["source"]), namespace)
'''
            run = subprocess.run([sys.executable, '-c', script, str(ROOT / 'training/finetune_colab.ipynb'), str(output)],
                                 cwd=ROOT, capture_output=True, text=True, check=False)
            self.assertEqual(run.returncode, 0, run.stderr)
            self.assertIn('Input and recorded gate checks passed', run.stdout)

    def test_unreviewed_eval_cannot_be_bundled(self) -> None:
        with tempfile.TemporaryDirectory() as directory:
            review = Path(directory) / 'blank.csv'
            questions = pack_common.read_jsonl(self.questions)
            review.write_bytes(question_review.make_csv(questions))
            with self.assertRaisesRegex(ValueError, 'valid and independent'):
                bundle_for_colab.validate_inputs(self.packs, self.draft, self.review, self.train,
                                                 self.questions, review, self.gate)

    def test_notebook_json_and_python_syntax(self) -> None:
        notebook = json.loads((ROOT / 'training/finetune_colab.ipynb').read_text(encoding='utf-8'))
        self.assertEqual(notebook['nbformat'], 4)
        masked = False
        for index, cell in enumerate(notebook['cells']):
            if cell['cell_type'] == 'code':
                self.assertEqual(cell['outputs'], [])
                self.assertIsNone(cell['execution_count'])
                tree = ast.parse(''.join(cell['source']), filename=f'cell-{index}')
                for node in ast.walk(tree):
                    if isinstance(node, ast.Call) and getattr(node.func, 'id', '') == 'train_on_responses_only':
                        args = {keyword.arg: keyword.value.value for keyword in node.keywords}
                        self.assertEqual(args['instruction_part'], '<start_of_turn>user\n')
                        self.assertEqual(args['response_part'], '<start_of_turn>model\n')
                        masked = True
        self.assertTrue(masked)


if __name__ == '__main__':
    unittest.main()
