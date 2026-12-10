#!/usr/bin/env python3
"""Markdown link parsing: code-block stripping, link iteration, anchor slugs."""
from __future__ import annotations

import re
from collections.abc import Iterator
from pathlib import Path

# `xxx.md` placeholders inside fenced blocks are not real links: strip the fences first.
STRIP_RE = re.compile(r"```.*?```", re.S)
LINK_RE = re.compile(r"\[([^\]]*)\]\(([^)]+)\)")

SKIP_DIRS = (".git", "node_modules")

__all__ = [
    "STRIP_RE",
    "LINK_RE",
    "SKIP_DIRS",
    "strip_code",
    "link_targets",
    "iter_links",
    "slugify",
    "anchors",
    "iter_md",
    "markdown_files",
    "read_text",
]


def strip_code(text: str) -> str:
    """Drop fenced code blocks; links in the body survive."""
    return STRIP_RE.sub("", text)


def link_targets(text: str) -> list[str]:
    """Target of every link in text, code blocks stripped."""
    return [m.group(2) for m in LINK_RE.finditer(strip_code(text))]


def iter_links(text: str) -> Iterator[tuple[str, str, str]]:
    """Yield `(label, file_part, fragment)` per link: the path before `#`, the anchor after it (empty if none)."""
    for m in LINK_RE.finditer(strip_code(text)):
        target = m.group(2)
        file_part, _, frag = target.partition("#")
        yield m.group(1), file_part, frag


def slugify(heading: str) -> str:
    """Approximate the GitHub anchor: drop `#` and surrounding space, keep word chars / CJK / hyphen / space, lowercase, hyphenate."""
    h = heading.strip().strip("#").strip()
    h = re.sub(r"[^\w\u4e00-\u9fff\- ]", "", h)
    return h.lower().replace(" ", "-")


def anchors(text: str) -> set[str]:
    """Anchor slugs of every heading in text."""
    body = strip_code(text)
    return {slugify(h) for h in re.findall(r"^#+ .+$", body, re.M)}


def iter_md(root: Path | str):
    """Yield every `.md` under root, skipping `.git` and `node_modules`."""
    for p in sorted(Path(root).rglob("*.md")):
        if any(part in SKIP_DIRS for part in p.parts):
            continue
        yield p


def markdown_files(roots: list[Path]) -> list[Path]:
    """Collect, de-duplicate and sort `.md` files across roots."""
    return sorted({p for root in roots for p in iter_md(root)})


def read_text(path: Path, cache: dict[Path, str] | None = None) -> str:
    """Read Markdown; with a cache each file is read only once."""
    if cache is None:
        return path.read_text(encoding="utf-8")
    text = cache.get(path)
    if text is None:
        text = path.read_text(encoding="utf-8")
        cache[path] = text
    return text
