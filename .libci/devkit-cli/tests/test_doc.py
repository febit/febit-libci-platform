#!/usr/bin/env python3
"""doc aggregate command tests (stdlib unittest)."""
from __future__ import annotations

import shutil
import tempfile
import unittest
from pathlib import Path

from commands.doc import run_checks

HEADER = "---\nname: a\ndescription: alpha\n---\n"
GOOD_TABLE = "| a | b |\n|---|---|\n| 1 | 2 |\n"


class DocAggregateTest(unittest.TestCase):
    def setUp(self):
        self.d = Path(tempfile.mkdtemp())
        (self.d / ".agent").mkdir()
        (self.d / "AGENTS.md").write_text("[a](.agent/a.md)\n", encoding="utf-8")
        (self.d / ".agent" / "a.md").write_text(HEADER + GOOD_TABLE, encoding="utf-8")

    def tearDown(self):
        shutil.rmtree(self.d, ignore_errors=True)

    def test_all_pass(self):
        results = run_checks(self.d)
        self.assertEqual([r["name"] for r in results],
                         ["frontmatter", "links", "reachability", "table", "symbol"])
        self.assertTrue(all(r["ok"] for r in results))

    def test_failures_aggregated(self):
        (self.d / ".agent" / "a.md").write_text(
            HEADER + "[x](missing.md)\n\n| a | b |\n| 1 | 2 |\n", encoding="utf-8")
        results = run_checks(self.d)
        failed = {r["name"] for r in results if not r["ok"]}
        self.assertEqual(failed, {"links", "table"})

    def test_skip(self):
        results = run_checks(self.d, {"links", "symbol"})
        self.assertEqual([r["name"] for r in results],
                         ["frontmatter", "reachability", "table"])


if __name__ == "__main__":
    unittest.main()
