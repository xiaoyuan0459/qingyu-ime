"""Properties of the two generators consuming the shared keyboard layout."""

import runpy
import unittest
from pathlib import Path

from ls17_table import load_pairs


class LayoutGeneratorTest(unittest.TestCase):
    def test_generation_is_order_independent_and_idempotent(self):
        script = runpy.run_path(str(Path(__file__).with_name("gen-ls17-algebra.py")))
        schema = Path(script["SCHEMA"]).read_text(encoding="utf-8")
        pairs = load_pairs()
        self.assertEqual(pairs["xun"], {"XQ", "XG"})
        for order in (list(pairs), sorted(pairs), sorted(pairs, reverse=True)):
            block = script["render"]({key: pairs[key] for key in order})
            self.assertEqual(script["ALGEBRA_RE"].search(schema)[0], block)
            result = schema
            for _ in range(3):
                result = script["ALGEBRA_RE"].sub(block, result, count=1)
                self.assertEqual(schema, result)

    def test_neighbor_rules_preserve_both_schemas_and_exclude_valid_spellings(self):
        script = runpy.run_path(str(Path(__file__).with_name("gen-adjacent-key-algebra.py")))
        sounds = set(load_pairs())
        alternates = script["load_alternates"](sounds)
        pairs, _ = script["build_table"](sounds, alternates)
        for sound, variant in pairs:
            self.assertIn(sound, sounds)
            self.assertNotIn(variant, sounds)
            self.assertNotIn(variant, alternates)
        for path in script["schema_paths"]():
            self.assertEqual(path.read_text(encoding="utf-8"), script["upsert"](path, script["render"](pairs)))
