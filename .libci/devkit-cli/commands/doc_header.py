#!/usr/bin/env python3
"""doc-header command group: check (doc header frontmatter validation)."""
from __future__ import annotations

import argparse
import json
from pathlib import Path

from lib import mdlink, paths
from lib.output import default_name, emit, rel_lines

REQUIRED_KEYS = ("name", "description")
HEADER_MARK = "---"


def parse_header(text: str) -> dict[str, str] | None:
    """Parse the leading YAML block as single-level `key: value`; None when absent or unclosed."""
    lines = text.split("\n")
    if not lines or lines[0].strip() != HEADER_MARK:
        return None
    for end, line in enumerate(lines[1:], start=1):
        if line.strip() != HEADER_MARK:
            continue
        header: dict[str, str] = {}
        for raw in lines[1:end]:
            key, sep, value = raw.partition(":")
            if sep:
                header[key.strip()] = value.strip()
        return header
    return None


def check_headers(files: list[Path], texts: dict[Path, str] | None = None) -> list[str]:
    """Problem list; empty means every document passed."""
    problems: list[str] = []
    for path in files:
        header = parse_header(mdlink.read_text(path, texts))
        if header is None:
            problems.append(f"{path}: missing frontmatter (first line must be --- with a closing ---)")
            continue
        for key in REQUIRED_KEYS:
            if not header.get(key):
                problems.append(f"{path}: missing {key}")
    return problems


def _cmd_check(args) -> int:
    wd = paths.workdir(args.workdir)
    files = mdlink.markdown_files([wd / root for root in args.roots])
    problems = check_headers(files)

    if args.format == "json":
        out = json.dumps(
            {"checked": len(files), "problems": [str(p) for p in problems]},
            ensure_ascii=False,
            indent=2,
        )
    else:
        out = f"{len(files)} documents / {len(problems)} header problems" + rel_lines(problems, wd)
    emit(out, args, default_name("doc-header", args.format))
    return 1 if problems else 0


def _reg_check(sp: argparse._SubParsersAction) -> None:
    p = sp.add_parser("check", help="validate doc header frontmatter (required keys)")
    p.add_argument("--roots", nargs="*", default=[".agent", "doc"], help="roots to check (relative to WORKDIR)")
    p.add_argument("--format", choices=("text", "json"), default="text", help="output format (default text)")
    p.add_argument("--output", nargs="?", const=True, default=None,
                   help="write the result to a file; omit the path to use WORKDIR/.tmp/")
    p.set_defaults(func=_cmd_check)


def register(subparsers: argparse._SubParsersAction) -> None:
    p = subparsers.add_parser("doc-header", help="doc header frontmatter check")
    sp = p.add_subparsers(dest="subcommand", metavar="<subcommand>")
    _reg_check(sp)
