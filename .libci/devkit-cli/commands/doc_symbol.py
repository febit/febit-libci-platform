#!/usr/bin/env python3
"""doc-symbol command group: check (do the fully-qualified types named in docs exist)."""
from __future__ import annotations

import argparse
import json
import os
import re
from pathlib import Path

from lib import mdlink, paths
from lib.output import default_name, emit, rel_lines

FQN_RE = re.compile(r"(?<![\w/.-])(?:[a-z_][\w$]*\.){2,}[A-Z][\w$]*")
# Fragments that deliberately show a failure quote names that cannot exist.
ERROR_CONTEXT = ("cannot find symbol", "编译失败", "报错", "不存在", "❌")
TOP_DECL = (
    r"^(?:public\s+|abstract\s+|final\s+|sealed\s+|non-sealed\s+|strictfp\s+)*"
    r"(?:class|interface|enum|record|@interface)\s+{name}\b"
)
SKIP_DIRS = {".git", ".gradle", ".idea", ".tmp", "build", "dist", "node_modules", "out"}


def _find_roots(base: Path) -> list[Path]:
    roots: list[Path] = []
    for dirpath, dirnames, _ in os.walk(base):
        dirnames[:] = sorted(d for d in dirnames if d not in SKIP_DIRS)
        p = Path(dirpath)
        if p.name == "java" and p.parent.name == "main" and p.parent.parent.name == "src":
            roots.append(p)
    return roots


def source_roots(wd: Path) -> list[Path]:
    """Every `src/main/java` under WORKDIR, plus external repos listed in DEVKIT_SOURCE_ROOTS (`:`-separated)."""
    roots = _find_roots(wd)
    extra = os.environ.get("DEVKIT_SOURCE_ROOTS", "")
    for item in filter(None, (x.strip() for x in extra.split(":"))):
        p = Path(item).expanduser()
        if p.is_dir():
            roots += _find_roots(p) or [p]
    return sorted(set(roots))


def _package_dirs(roots: list[Path], package: str) -> list[Path]:
    tail = package.replace(".", os.sep)
    return [r / tail for r in roots if (r / tail).is_dir()]


def _has_top_level_type(pkg_dir: Path, name: str) -> bool:
    pat = re.compile(TOP_DECL.format(name=re.escape(name)), re.M)
    for src in pkg_dir.glob("*.java"):
        if pat.search(src.read_text(encoding="utf-8", errors="ignore")):
            return True
    return False


def _candidate_fqn(token: str) -> str | None:
    """Accept only the `a.b.C` shape: capitalized last segment, package-like prefix."""
    parts = token.split(".")
    if len(parts) < 3:
        return None
    if not parts[-1][:1].isupper():
        return None
    if not all(p[:1].islower() or p.islower() for p in parts[:-1]):
        return None
    return token


def check(files: list[Path], roots: list[Path],
          texts: dict[Path, str] | None = None) -> list[str]:
    """Prefer missing a case over a false positive: an absent package counts as external, nested types are out of scope."""
    problems: list[str] = []
    cache: dict[str, bool | None] = {}
    for path in files:
        lines = mdlink.read_text(path, texts).split("\n")
        fence = False
        for no, line in enumerate(lines, 1):
            if line.startswith("```"):
                fence = not fence
                continue
            if fence:
                continue
            if any(mark in line for mark in ERROR_CONTEXT):
                continue
            for token in FQN_RE.findall(line):
                fqn = _candidate_fqn(token)
                if fqn is None:
                    continue
                if fqn not in cache:
                    package, _, name = fqn.rpartition(".")
                    dirs = _package_dirs(roots, package)
                    cache[fqn] = None if not dirs else any(_has_top_level_type(d, name) for d in dirs)
                verdict = cache[fqn]
                if verdict is False:
                    problems.append(f"{path}:{no}: `{fqn}` -- package exists but has no such top-level type")
    return problems


def _cmd_check(args) -> int:
    wd = paths.workdir(args.workdir)
    files = mdlink.markdown_files([wd / root for root in args.roots])
    problems = check(files, source_roots(wd))

    if args.format == "json":
        out = json.dumps(
            {"checked": len(files), "problems": problems}, ensure_ascii=False, indent=2
        )
    else:
        out = f"{len(files)} documents / {len(problems)} symbol problems" + rel_lines(problems, wd)
    emit(out, args, default_name("doc-symbol", args.format))
    return 1 if problems else 0


def _reg_check(sp: argparse._SubParsersAction) -> None:
    p = sp.add_parser("check", help="validate that fully-qualified types named in docs exist")
    p.add_argument("--roots", nargs="*", default=[".agent", "doc"], help="roots to check (relative to WORKDIR)")
    p.add_argument("--format", choices=("text", "json"), default="text", help="output format (default text)")
    p.add_argument("--output", nargs="?", const=True, default=None,
                   help="write the result to a file; omit the path to use WORKDIR/.tmp/")
    p.set_defaults(func=_cmd_check)


def register(subparsers: argparse._SubParsersAction) -> None:
    p = subparsers.add_parser("doc-symbol", help="existence check for types named in docs")
    sp = p.add_subparsers(dest="subcommand", metavar="<subcommand>")
    _reg_check(sp)
