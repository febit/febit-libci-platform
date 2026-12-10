#!/usr/bin/env python3
"""doc-symbol decision boundaries: nested types are not top-level, unknown packages are skipped, error samples are ignored."""
from __future__ import annotations

import tempfile
import unittest
from pathlib import Path

from commands import doc_symbol


def _write(root: Path, rel: str, text: str) -> Path:
    path = root / rel
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(text, encoding="utf-8")
    return path


class CandidateTest(unittest.TestCase):
    def test_accepts_fqn(self):
        self.assertEqual(
            doc_symbol._candidate_fqn("org.febit.common.jooq.SearchForm"),
            "org.febit.common.jooq.SearchForm",
        )

    def test_rejects_non_fqn(self):
        for token in ("T.PLAN_ID", "findBy", "doc/design/x.md", "a.b.c", "1.2.3"):
            self.assertIsNone(doc_symbol._candidate_fqn(token), token)


class TopLevelTypeTest(unittest.TestCase):
    def test_nested_declaration_is_not_top_level(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            pkg = root / "org/febit/common/jooq"
            _write(
                root,
                "org/febit/common/jooq/SearchForm.java",
                "package org.febit.common.jooq;\n\npublic interface SearchForm {\n"
                "    @interface IsNotNull {}\n}\n",
            )
            self.assertTrue(doc_symbol._has_top_level_type(pkg, "SearchForm"))
            self.assertFalse(doc_symbol._has_top_level_type(pkg, "IsNotNull"))

    def test_top_level_declaration_with_modifiers(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            pkg = root / "a/b"
            _write(root, "a/b/Foo.java", "package a.b;\n\npublic final class Foo {}\n")
            self.assertTrue(doc_symbol._has_top_level_type(pkg, "Foo"))


class CheckTest(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.root = Path(self.tmp.name)
        self.src = self.root / "src/main/java"
        _write(self.src, "a/b/Real.java", "package a.b;\n\npublic class Real {}\n")
        _write(
            self.src,
            "a/b/Holder.java",
            "package a.b;\n\npublic interface Holder {\n    @interface Nested {}\n}\n",
        )
        self.roots = [self.src]

    def tearDown(self):
        self.tmp.cleanup()

    def _doc(self, text: str) -> Path:
        return _write(self.root, "doc.md", text)

    def test_flags_missing_top_level(self):
        problems = doc_symbol.check([self._doc("use `a.b.Nested`\n")], self.roots)
        self.assertEqual(len(problems), 1)
        self.assertIn("a.b.Nested", problems[0])

    def test_passes_existing_type(self):
        self.assertEqual(doc_symbol.check([self._doc("use `a.b.Real`\n")], self.roots), [])

    def test_skips_unknown_package(self):
        self.assertEqual(doc_symbol.check([self._doc("use `x.y.Zed`\n")], self.roots), [])

    def test_skips_error_demo_line(self):
        text = "`a.b.Nested` → `cannot find symbol`\n"
        self.assertEqual(doc_symbol.check([self._doc(text)], self.roots), [])

    def test_skips_code_fence(self):
        text = "```java\nimport a.b.Nested;\n```\n"
        self.assertEqual(doc_symbol.check([self._doc(text)], self.roots), [])


if __name__ == "__main__":
    unittest.main()
