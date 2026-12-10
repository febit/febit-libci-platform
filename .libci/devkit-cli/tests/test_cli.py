#!/usr/bin/env python3
"""CLI dispatch-layer tests (stdlib unittest)."""
from __future__ import annotations

import unittest

from cli import _build_parser, _help_target


class HelpRoutingTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.parser = _build_parser()

    def test_top_level(self):
        self.assertIs(_help_target(self.parser, []), self.parser)

    def test_nested_levels(self):
        self.assertIsNotNone(_help_target(self.parser, ["coverage"]))
        self.assertIsNotNone(_help_target(self.parser, ["coverage", "check"]))
        self.assertIsNotNone(_help_target(self.parser, ["doc", "check"]))
        self.assertIsNotNone(_help_target(self.parser, ["doc-links", "reachability"]))

    def test_unknown_path(self):
        self.assertIsNone(_help_target(self.parser, ["bogus"]))
        self.assertIsNone(_help_target(self.parser, ["coverage", "bogus"]))

    def test_help_default_installed_per_level(self):
        # Without a subcommand each level must answer for itself, never fall back to top-level usage.
        for path in ([], ["coverage"], ["doc-links"]):
            target = _help_target(self.parser, path)
            self.assertIsNotNone(target.get_default("func"), f"missing func at {path}")


if __name__ == "__main__":
    unittest.main()
