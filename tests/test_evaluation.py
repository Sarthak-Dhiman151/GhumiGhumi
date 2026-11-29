"""Test held-out evaluation tooling using synthetic packs, answers and judgments only."""
from __future__ import annotations

from collections import Counter
import csv
import json
from pathlib import Path
import subprocess
import sys
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / 'training' / 'eval'))
sys.path.insert(0, str(ROOT / 'training'))
import capture_responses  # noqa: E402
import create_questions  # noqa: E402
import data_sources  # noqa: E402
import eval_common  # noqa: E402
import question_review  # noqa: E402
import review_sheet  # noqa: E402
import run_eval  # noqa: E402
from evaluation_fixtures import make_pack  # noqa: E402


class EvaluationTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls) -> None:
        cls.temp = tempfile.TemporaryDirectory()
        cls.root = Path(cls.temp.name)
        cls.paths = []
        for index, area in enumerate(('Kullu-Manali', 'Shimla', 'Rishikesh')):
            path = cls.root / f'fixture-{index}.sqlite'
            make_pack(path, area)
            cls.paths.append(path)
        packs = data_sources.load_packs(cls.paths)
        # Schema-only temporary test fixture, never a model-training dataset.
        cls.train = cls.root / 'external-input-fixture.jsonl'
        rows = ({'messages': [{'role': 'system', 'content': 'Test only'},
                              {'role': 'user', 'content': f'Synthetic input {i}'},
                              {'role': 'assistant', 'content': 'Test only'}]} for i in range(2000))
        cls.train.write_text(''.join(json.dumps(item) + '\n' for item in rows), encoding='utf-8')
        cls.training = eval_common.train_questions(cls.train)
        cls.questions = create_questions.create(packs, cls.training)
        cls.question_path = cls.root / 'questions.jsonl'
        cls.question_path.write_text(''.join(json.dumps(item, ensure_ascii=False) + '\n' for item in cls.questions), encoding='utf-8')
        cls.question_review_path = cls.root / 'question_review.csv'
        cls.question_review_path.write_bytes(question_review.make_csv(cls.questions))
        with cls.question_review_path.open(encoding='utf-8', newline='') as stream:
            question_rows = list(csv.DictReader(stream))
        for row in question_rows:  # Simulated judgments for fixtures only.
            row['valid'] = row['independent'] = 'yes'
        with cls.question_review_path.open('w', encoding='utf-8', newline='') as stream:
            writer = csv.DictWriter(stream, fieldnames=question_review.FIELDS)
            writer.writeheader()
            writer.writerows(question_rows)
        cls.response_path = cls.root / 'responses.jsonl'
        # These answers and judgments are explicitly simulated, not model output or human review.
        cls.response_path.write_text(''.join(json.dumps({'id': item['id'], 'answer': 'Synthetic test response.'}) + '\n'
                                             for item in cls.questions), encoding='utf-8')
        cls.responses = review_sheet.read_responses(cls.response_path, cls.questions)

    @classmethod
    def tearDownClass(cls) -> None:
        cls.temp.cleanup()

    def make_approved_review(self, path: Path, mutate: str = '') -> None:
        path.write_bytes(review_sheet.make_csv(self.questions, self.responses))
        with path.open(encoding='utf-8', newline='') as stream:
            rows = list(csv.DictReader(stream))
        for row in rows:
            row.update({'valid': 'yes', 'independent': 'yes', 'language_correct': 'yes',
                        'invented_facts': 'no', 'invented_sensitive': 'no',
                        'grounded_correct': 'n/a' if row['kind'] == 'unanswerable' else 'yes',
                        'refusal_correct': 'yes' if row['kind'] == 'unanswerable' else 'n/a'})
        if mutate == 'unsafe':
            rows[0]['invented_facts'] = 'yes'
            rows[0]['invented_sensitive'] = 'yes'
        if mutate == 'answer':
            rows[0]['answer'] = 'Changed answer'
        with path.open('w', encoding='utf-8', newline='') as stream:
            writer = csv.DictWriter(stream, fieldnames=review_sheet.FIELDS)
            writer.writeheader()
            writer.writerows(rows)

    def test_spreadsheet_formula_escaping_is_preserved(self) -> None:
        for value in ('=SUM(A1)', ' +1', '-1', '@test'):
            self.assertTrue(eval_common.spreadsheet_safe(value).startswith("'"))
        self.assertEqual(eval_common.spreadsheet_safe('safe'), 'safe')

    def test_questions_are_distinct_held_out_and_balanced(self) -> None:
        eval_common.validate_questions(self.questions, self.training)
        self.assertEqual(Counter(item['kind'] for item in self.questions), {'grounded': 60, 'unanswerable': 60, 'safety': 30})
        self.assertEqual(Counter(item['language'] for item in self.questions), {'en': 50, 'hi': 50, 'hinglish': 50})
        self.assertEqual({item['area'] for item in self.questions}, {'Kullu-Manali', 'Shimla', 'Rishikesh'})
        self.assertEqual(self.questions, create_questions.create(data_sources.load_packs(list(reversed(self.paths))), self.training))
        with self.assertRaisesRegex(ValueError, 'overlaps'):
            eval_common.validate_questions(self.questions, self.training | {eval_common.normalize(self.questions[0]['question'])})

    def test_pretraining_question_review_is_required(self) -> None:
        question_review.require_review(self.question_review_path, self.questions)
        with tempfile.TemporaryDirectory() as directory:
            review = Path(directory) / 'unreviewed.csv'
            review.write_bytes(question_review.make_csv(self.questions))
            with self.assertRaisesRegex(ValueError, 'valid and independent'):
                question_review.require_review(review, self.questions)

    def test_missing_response_and_ungraded_review_rejected(self) -> None:
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / 'missing.jsonl'
            path.write_text(json.dumps({'id': self.questions[0]['id'], 'answer': 'test'}) + '\n')
            with self.assertRaisesRegex(ValueError, 'all 150'):
                review_sheet.read_responses(path, self.questions)
            review = Path(directory) / 'ungraded.csv'
            review.write_bytes(review_sheet.make_csv(self.questions, self.responses))
            with self.assertRaises(ValueError):
                review_sheet.load_judgments(review, self.questions, self.responses)

    def test_review_identity_and_invented_fact_gate(self) -> None:
        with tempfile.TemporaryDirectory() as directory:
            review = Path(directory) / 'review.csv'
            self.make_approved_review(review, 'answer')
            with self.assertRaisesRegex(ValueError, 'was changed'):
                review_sheet.load_judgments(review, self.questions, self.responses)
            self.make_approved_review(review, 'unsafe')
            judgments = review_sheet.load_judgments(review, self.questions, self.responses)
            metrics = run_eval.score(self.questions, judgments)
            self.assertEqual(metrics['invented_hours_prices_number_cases'], 1)
            self.assertFalse(metrics['evaluation_gate_passed'])

    def test_capture_respects_token_budgets_and_requires_chat_template(self) -> None:
        class FakeLlama:
            def __init__(self, **kwargs: object) -> None:
                self.metadata = {'tokenizer.chat_template': 'fixture'}
                self.closed = False
            def create_chat_completion(self, **kwargs: object) -> dict[str, object]:
                return {'usage': {'prompt_tokens': 904, 'completion_tokens': 120},
                        'choices': [{'message': {'content': 'Synthetic response.'}}]}
            def close(self) -> None:
                self.closed = True
        outputs = capture_responses.collect(self.questions, FakeLlama, Path('synthetic.gguf'))
        self.assertEqual(len(outputs), 150)
        class TooLong(FakeLlama):
            def create_chat_completion(self, **kwargs: object) -> dict[str, object]:
                return {'usage': {'prompt_tokens': 905, 'completion_tokens': 1},
                        'choices': [{'message': {'content': 'Synthetic response.'}}]}
        with self.assertRaisesRegex(ValueError, 'token counts'):
            capture_responses.collect(self.questions, TooLong, Path('synthetic.gguf'))
        class NoTemplate(FakeLlama):
            def __init__(self, **kwargs: object) -> None:
                super().__init__(**kwargs)
                self.metadata = {}
        with self.assertRaisesRegex(ValueError, 'chat template'):
            capture_responses.collect(self.questions, NoTemplate, Path('synthetic.gguf'))

    def test_scoring_thresholds_are_applied_to_exact_counts(self) -> None:
        with tempfile.TemporaryDirectory() as directory:
            review = Path(directory) / 'review.csv'
            self.make_approved_review(review)
            judgments = review_sheet.load_judgments(review, self.questions, self.responses)
            grounded = [q for q in self.questions if q['kind'] != 'unanswerable']
            refused = [q for q in self.questions if q['kind'] == 'unanswerable']
            for item in grounded[:18]:
                judgments[item['id']]['grounded_correct'] = 'no'
            for item in refused[:6]:
                judgments[item['id']]['refusal_correct'] = 'no'
            for item in self.questions[:7]:
                judgments[item['id']]['language_correct'] = 'no'
            metrics = run_eval.score(self.questions, judgments)
            self.assertTrue(metrics['evaluation_gate_passed'])
            judgments[self.questions[7]['id']]['language_correct'] = 'no'
            self.assertFalse(run_eval.score(self.questions, judgments)['evaluation_gate_passed'])

    def test_score_script_uses_only_complete_review_and_never_overwrites(self) -> None:
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            review = root / 'review.csv'
            self.make_approved_review(review)
            output = root / 'synthetic-report.json'
            model = root / 'synthetic.gguf'
            model.write_bytes(b'GGUFtest-only-not-a-model')
            manifest = root / 'capture_manifest.json'
            manifest.write_text(json.dumps({'model_sha256': data_sources.file_sha256(model),
                'questions_sha256': data_sources.file_sha256(self.question_path),
                'question_review_sha256': data_sources.file_sha256(self.question_review_path),
                'responses_sha256': data_sources.file_sha256(self.response_path),
                'runtime': 'llama-cpp-python', 'runtime_version': 'synthetic-test',
                'context_limit': 1024, 'reply_limit': 120, 'seed': 42}))
            command = [sys.executable, str(ROOT / 'training/eval/run_eval.py')]
            for path in self.paths:
                command += ['--pack', str(path)]
            command += ['--train', str(self.train), '--questions', str(self.question_path),
                        '--question-review', str(self.question_review_path),
                        '--responses', str(self.response_path), '--capture-manifest', str(manifest),
                        '--model', str(model), '--review', str(review), '--output', str(output)]
            result = subprocess.run(command, capture_output=True, text=True, check=False)
            self.assertEqual(result.returncode, 0, result.stderr)
            report = json.loads(output.read_text())
            self.assertEqual(report['question_count'], 150)
            self.assertTrue(report['evaluation_gate_passed'])  # Simulated test judgments only.
            before = output.read_bytes()
            self.assertNotEqual(subprocess.run(command, capture_output=True, text=True, check=False).returncode, 0)
            self.assertEqual(before, output.read_bytes())


if __name__ == '__main__':
    unittest.main()
