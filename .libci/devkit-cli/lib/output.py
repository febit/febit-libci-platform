#!/usr/bin/env python3
"""Command output: stdout, .tmp, or an explicit path; plus default artifact names."""
from __future__ import annotations

import os
from pathlib import Path

from lib import paths

__all__ = ["default_name", "emit", "rel_lines"]


def default_name(stem: str, fmt: str) -> str:
    """`<stem>.json` / `<stem>.txt`, matching `--format`."""
    return f"{stem}.json" if fmt == "json" else f"{stem}.txt"


def emit(out: str, args, name: str) -> None:
    """Print to stdout; `--output` without a value writes .tmp/<name>, with a value writes that path."""
    if args.output:
        dest = (
            paths.tmpdir(args.workdir) / name
            if args.output is True
            else Path(args.output)
        )
        dest.parent.mkdir(parents=True, exist_ok=True)
        dest.write_text(out, encoding="utf-8")
        print(f"written to: {dest}")
    else:
        print(out)


def rel_lines(problems: list[str], wd: Path) -> str:
    """Render problems as indented lines made relative to WORKDIR."""
    return "".join("\n  " + os.path.relpath(p, wd) for p in problems)
