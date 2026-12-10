#!/usr/bin/env python3
"""doc-table command group: check (Markdown table structure)."""
from __future__ import annotations

import argparse
import json
import re
from pathlib import Path

from lib import mdlink, paths
from lib.output import default_name, emit, rel_lines

SEP_CELL_RE = re.compile(r"^:?-+:?$")


def split_row(line: str) -> list[str]:
    """Split on unescaped `|`; leading and trailing pipes are not cells."""
    body = line.strip()
    if body.startswith("|"):
        body = body[1:]
    if body.endswith("|") and not body.endswith("\\|"):
        body = body[:-1]
    cells: list[str] = []
    cur = ""
    i = 0
    while i < len(body):
        ch = body[i]
        if ch == "\\" and i + 1 < len(body):
            cur += body[i : i + 2]
            i += 2
            continue
        if ch == "|":
            cells.append(cur)
            cur = ""
        else:
            cur += ch
        i += 1
    cells.append(cur)
    return cells


def is_row(line: str) -> bool:
    return line.lstrip().startswith("|")


def is_separator(line: str) -> bool:
    cells = [c.strip() for c in split_row(line)]
    return bool(cells) and all(SEP_CELL_RE.match(c) for c in cells)


def check_tables(files: list[Path], texts: dict[Path, str] | None = None) -> list[str]:
    """Judge render-breaking structure only; column alignment is the IDE's business. Problem list, empty means all passed."""
    problems: list[str] = []
    for path in files:
        lines = mdlink.read_text(path, texts).split("\n")
        i = 0
        fence = False
        while i < len(lines):
            if lines[i].startswith("```"):
                fence = not fence
                i += 1
                continue
            if fence or not is_row(lines[i]):
                i += 1
                continue
            j = i
            while j < len(lines) and is_row(lines[j]):
                j += 1
            block = lines[i:j]
            if len(block) >= 2:
                problems += _check_block(path, i + 1, block)
            i = j
    return problems


def _check_block(path: Path, start: int, block: list[str]) -> list[str]:
    problems: list[str] = []
    width = len(split_row(block[0]))
    if not is_separator(block[1]):
        problems.append(f"{path}:{start + 1}: line 2 is not a separator row, so the block will not render as a table")
    for offset, line in enumerate(block):
        cells = len(split_row(line))
        if cells != width:
            problems.append(
                f"{path}:{start + offset}: column count differs from the header (header {width}, here {cells})",
            )
    return problems


def _cmd_check(args) -> int:
    wd = paths.workdir(args.workdir)
    files = mdlink.markdown_files([wd / root for root in args.roots])
    problems = check_tables(files)

    if args.format == "json":
        out = json.dumps(
            {"checked": len(files), "problems": problems},
            ensure_ascii=False,
            indent=2,
        )
    else:
        out = f"{len(files)} documents / {len(problems)} table problems" + rel_lines(problems, wd)
    emit(out, args, default_name("doc-table", args.format))
    return 1 if problems else 0


def _reg_check(sp: argparse._SubParsersAction) -> None:
    p = sp.add_parser("check", help="validate table structure (separator row, consistent column count)")
    p.add_argument("--roots", nargs="*", default=[".agent", "doc"], help="roots to check (relative to WORKDIR)")
    p.add_argument("--format", choices=("text", "json"), default="text", help="output format (default text)")
    p.add_argument("--output", nargs="?", const=True, default=None,
                   help="write the result to a file; omit the path to use WORKDIR/.tmp/")
    p.set_defaults(func=_cmd_check)


def register(subparsers: argparse._SubParsersAction) -> None:
    p = subparsers.add_parser("doc-table", help="Markdown table structure check")
    sp = p.add_subparsers(dest="subcommand", metavar="<subcommand>")
    _reg_check(sp)
