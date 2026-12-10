#!/usr/bin/env python3
"""Core lib contracts (stdlib unittest): jacoco parsing / percent aggregation, mdlink links / anchors."""
from __future__ import annotations

import tempfile
import unittest
from pathlib import Path

from lib import jacoco, mdlink


class JacocoTest(unittest.TestCase):
    def _write(self, counters: list[tuple[str, int, int]]) -> Path:
        body = "".join(
            f'<counter type="{t}" missed="{m}" covered="{c}"/>' for t, m, c in counters
        )
        xml = f'<?xml version="1.0"?><report name="t">{body}</report>'
        f = tempfile.NamedTemporaryFile("w", suffix=".xml", delete=False)
        f.write(xml)
        f.close()
        return Path(f.name)

    def test_read_counters(self):
        p = self._write([("INSTRUCTION", 2, 8), ("LINE", 1, 9), ("BRANCH", 1, 3)])
        try:
            c = jacoco.read_counters(p)
            self.assertEqual(c["instruction"], (8, 10))   # (covered, total)
            self.assertEqual(c["line"], (9, 10))
            self.assertEqual(c["branch"], (3, 4))
        finally:
            p.unlink()

    def test_percent(self):
        c = {"instruction": (8, 10), "branch": (0, 0)}
        p = jacoco.percent(c)
        self.assertEqual(p["instruction"], 80.0)
        self.assertEqual(p["branch"], 100.0)   # total=0 -> 100.0 (avoids division by zero)

    def test_sum_counters(self):
        rows = {"a": {"instruction": (8, 10)}, "b": {"instruction": (2, 10)}}
        s = jacoco.sum_counters(rows)
        self.assertEqual(s["instruction"], (10, 20))   # summed by covered/total, not averaged

    def test_discover_reports_covers_both_layouts(self):
        with tempfile.TemporaryDirectory() as d:
            root = Path(d)
            top = root / "libci-console" / jacoco.REPORT_RELPATH
            nested = root / jacoco.NESTED_MODULES_DIR / "webhook" / jacoco.REPORT_RELPATH
            for f in (top, nested):
                f.parent.mkdir(parents=True)
                f.write_text("<report/>", encoding="utf-8")
            found = jacoco.discover_reports(root)
            self.assertEqual(found, [top, nested])
            # Nested modules are keyed by Gradle project name, not directory name
            self.assertEqual(jacoco.module_of(nested, root), "libci-webhook")
            self.assertEqual(jacoco.module_of(top, root), "libci-console")
            self.assertEqual(jacoco.module_dir("libci-webhook", root),
                             root / jacoco.NESTED_MODULES_DIR / "webhook")


class MdLinkTest(unittest.TestCase):
    def test_iter_links_skips_code(self):
        text = "见 [真实](a.md) 和 ```[假](b.md)```"
        self.assertEqual(list(mdlink.iter_links(text)), [("真实", "a.md", "")])

    def test_iter_links_fragment(self):
        self.assertEqual(list(mdlink.iter_links("[x](doc.md#sec-1)")),
                         [("x", "doc.md", "sec-1")])

    def test_link_targets_strips_code(self):
        text = "[a](a.md) ```[b](b.md)```"
        self.assertEqual(mdlink.link_targets(text), ["a.md"])

    def test_slugify(self):
        self.assertEqual(mdlink.slugify("Hello World"), "hello-world")
        # CJK headings keep their characters: docs link to Chinese anchors.
        self.assertEqual(mdlink.slugify("## 安装说明"), "安装说明")

    def test_anchors(self):
        text = "# Title\n## 安装说明\n### Sub"
        anchors = mdlink.anchors(text)
        self.assertIn("title", anchors)
        self.assertIn("安装说明", anchors)
        self.assertIn("sub", anchors)


if __name__ == "__main__":
    unittest.main()
