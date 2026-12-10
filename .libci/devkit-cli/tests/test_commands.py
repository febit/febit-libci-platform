#!/usr/bin/env python3
"""Command-layer logic tests (stdlib unittest)."""
from __future__ import annotations

import shutil
import tempfile
import unittest
from pathlib import Path

from commands.coverage import judge, render_table
from commands.doc_header import check_headers, parse_header
from commands.doc_table import check_tables, split_row
from commands.doc_links import _norm, all_docs, bfs, detect_orphans
from lib import jacoco


class CoverageLogicTest(unittest.TestCase):
    def test_judge_failure(self):
        current = {"modA": {"instruction": 70.0}, jacoco.TOTAL_KEY: {"instruction": 90.0}}
        fails = judge(current, {"modA": {"instruction": 80.0}}, [])
        self.assertEqual(len(fails), 1)
        self.assertIn("modA instruction 70.0% < 80.0%", fails[0])

    def test_judge_pass_within_eps(self):
        # 79.98 is within EPS of 80.0 (80.0 - 0.05 = 79.95), so it passes.
        current = {"modA": {"instruction": 79.98}}
        self.assertEqual(judge(current, {"modA": {"instruction": 80.0}}, []), [])

    def test_judge_missing_module(self):
        current = {"modA": {"instruction": 90.0}}
        fails = judge(current, {"modB": {"instruction": 80.0}}, missing=["modB"])
        self.assertTrue(any("modB" in f for f in fails))

    def test_render_table(self):
        current = {
            "modA": {"instruction": 70.0, "branch": 50.0, "line": 60.0, "method": 80.0, "class": 90.0},
            jacoco.TOTAL_KEY: {"instruction": 75.0, "branch": 55.0, "line": 65.0, "method": 85.0, "class": 95.0},
        }
        out = render_table(current)
        self.assertIn("modA", out)
        self.assertIn("TOTAL", out)
        self.assertIn("instruction", out)


class DocLinksLogicTest(unittest.TestCase):
    def setUp(self):
        self.d = tempfile.mkdtemp()

    def tearDown(self):
        shutil.rmtree(self.d, ignore_errors=True)

    def _p(self, name: str) -> str:
        return str(Path(self.d) / name)

    def test_bfs_and_orphan(self):
        Path(self._p("entry.md")).write_text("[a](a.md)\n", encoding="utf-8")
        Path(self._p("a.md")).write_text("see [c](c.md)\n", encoding="utf-8")
        Path(self._p("c.md")).write_text("ok\n", encoding="utf-8")
        Path(self._p("b.md")).write_text("orphan\n", encoding="utf-8")
        seen = bfs(self._p("entry.md"))
        docs = all_docs(self.d)
        missing = sorted(docs - seen)
        self.assertIn(_norm(self._p("b.md")), missing)
        orphans = detect_orphans(missing, docs, self._p("entry.md"))
        self.assertEqual(orphans, [_norm(self._p("b.md"))])


class DocHeaderLogicTest(unittest.TestCase):
    def setUp(self):
        self.d = tempfile.mkdtemp()

    def tearDown(self):
        shutil.rmtree(self.d, ignore_errors=True)

    def _doc(self, name: str, body: str) -> Path:
        p = Path(self.d) / name
        p.write_text(body, encoding="utf-8")
        return p

    def test_parse_header(self):
        header = parse_header("---\nname: a-b\ndescription: usage\n---\n\n# Title\n")
        self.assertEqual(header, {"name": "a-b", "description": "usage"})
        self.assertIsNone(parse_header("# no header\n"))
        self.assertIsNone(parse_header("---\nname: a-b\n"))  # not closed

    def test_valid(self):
        files = [
            self._doc("a.md", "---\nname: a\ndescription: alpha\n---\n"),
            self._doc("b.md", "---\nname: b-2\ndescription: beta\n---\n"),
        ]
        self.assertEqual(check_headers(files), [])

    def test_missing_header_and_keys(self):
        files = [
            self._doc("a.md", "# no header\n"),
            self._doc("b.md", "---\nname: b\n---\n"),
        ]
        problems = check_headers(files)
        self.assertTrue(any("missing frontmatter" in p for p in problems))
        self.assertTrue(any("missing description" in p for p in problems))

    def test_names_are_not_constrained(self):
        files = [
            self._doc("a.md", "---\nname: 代码健康与防腐\ndescription: alpha\n---\n"),
            self._doc("b.md", "---\nname: 代码健康与防腐\ndescription: beta\n---\n"),
            self._doc("c.md", "---\nname: Bad_Name\ndescription: gamma\n---\n"),
        ]
        self.assertEqual(check_headers(files), [])


class DocTableLogicTest(unittest.TestCase):
    def setUp(self):
        self.d = tempfile.mkdtemp()

    def tearDown(self):
        shutil.rmtree(self.d, ignore_errors=True)

    def _doc(self, body: str) -> Path:
        p = Path(self.d) / "t.md"
        p.write_text(body, encoding="utf-8")
        return p

    def test_split_row_escaped_pipe(self):
        self.assertEqual([c.strip() for c in split_row("| a | `b\\|c` |")], ["a", "`b\\|c`"])
        self.assertEqual([c.strip() for c in split_row("| a | b")], ["a", "b"])

    def test_valid_table(self):
        files = [self._doc("| a | b |\n|---|---|\n| 1 | 2 |\n")]
        self.assertEqual(check_tables(files), [])

    def test_missing_separator(self):
        files = [self._doc("| a | b |\n| 1 | 2 |\n")]
        problems = check_tables(files)
        self.assertEqual(len(problems), 1)
        self.assertIn("not a separator row", problems[0])

    def test_column_count(self):
        files = [self._doc("| a | b |\n|---|---|\n| 1 | 2 | 3 |\n")]
        problems = check_tables(files)
        self.assertEqual(len(problems), 1)
        self.assertIn("header 2, here 3", problems[0])

    def test_fenced_block_ignored(self):
        files = [self._doc("```\n| a | b |\n| 1 | 2 | 3 |\n```\n")]
        self.assertEqual(check_tables(files), [])


if __name__ == "__main__":
    unittest.main()
