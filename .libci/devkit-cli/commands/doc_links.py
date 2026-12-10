#!/usr/bin/env python3
"""doc-links command group: check (link validity) / reachability."""
from __future__ import annotations

import argparse
import json
import os
import re
import sys
from collections import deque
from pathlib import Path

from lib import mdlink, paths
from lib.output import default_name, emit


def _norm(p: str) -> str:
    return str(Path(p).resolve())


def check_links(files: list[Path],
                texts: dict[Path, str] | None = None) -> tuple[list[str], list[str]]:
    """Return (broken links, missing anchors)."""
    broken: list[str] = []
    anchor_bad: list[str] = []
    anchor_cache: dict[Path, set[str]] = {}
    for path in files:
        for label, file_part, frag in mdlink.iter_links(mdlink.read_text(path, texts)):
            if not file_part or file_part.startswith(("http", "mailto")):
                continue
            full = (path.parent / file_part).resolve()
            if not full.exists():
                broken.append(f"{path}: [{label}] -> {file_part}{('#' + frag) if frag else ''}")
                continue
            if frag:
                if full not in anchor_cache:
                    anchor_cache[full] = mdlink.anchors(mdlink.read_text(full, texts))
                if mdlink.slugify(frag) not in anchor_cache[full]:
                    anchor_bad.append(f"{path}: [{label}] -> {file_part}#{frag}")
    return broken, anchor_bad


def _cmd_check(args) -> int:
    wd = paths.workdir(args.workdir)
    files = mdlink.markdown_files([wd / root for root in args.roots])
    top = wd / "AGENTS.md"
    if top.exists():
        files = sorted({*files, top})

    broken, anchor_bad = check_links(files)
    payload = {"broken": broken, "anchor_bad": anchor_bad}
    if args.format == "json":
        out = json.dumps(payload, ensure_ascii=False, indent=2)
    else:
        out = f"broken {len(broken)} / anchors missing {len(anchor_bad)}"
        for problem in broken + anchor_bad:
            out += "\n  " + problem
    emit(out, args, default_name("doc-links", args.format))
    return 1 if (broken or anchor_bad) else 0


def _reg_check(sp: argparse._SubParsersAction) -> None:
    p = sp.add_parser("check", help="validate Markdown link targets and anchors")
    p.add_argument("--roots", nargs="*", default=[".agent", "doc"], help="roots to check (relative to WORKDIR)")
    p.add_argument("--format", choices=("text", "json"), default="text", help="output format (default text)")
    p.add_argument("--output", nargs="?", const=True, default=None,
                   help="write the result to a file; omit the path to use WORKDIR/.tmp/")
    p.set_defaults(func=_cmd_check)


def bfs(entry: str, texts: dict[Path, str] | None = None) -> set[str]:
    seen: set[str] = set()
    q: deque[str] = deque()
    start = _norm(entry)
    if not Path(start).exists():
        print(f"!! entry not found: {entry}", file=sys.stderr)
        return seen
    seen.add(start)
    q.append(start)
    while q:
        cur = q.popleft()
        for m in mdlink.LINK_RE.finditer(mdlink.strip_code(mdlink.read_text(Path(cur), texts))):
            tgt = m.group(2).split("#")[0]
            if not tgt or tgt.startswith(("http", "mailto")):
                continue
            full = _norm(Path(cur).parent / tgt)
            if full.endswith(".md") and Path(full).exists():
                if full not in seen:
                    seen.add(full)
                    q.append(full)
            elif Path(full).is_dir():
                for f in sorted(Path(full).rglob("*.md")):
                    s = _norm(f)
                    if s not in seen:
                        seen.add(s)
                        q.append(s)
    return seen


def all_docs(root: str) -> set[str]:
    return {_norm(str(p)) for p in mdlink.iter_md(root)}


def detect_orphans(missing: list[str], docs: set[str], entry: str,
                   texts: dict[Path, str] | None = None) -> list[str]:
    bodies = {d: mdlink.strip_code(mdlink.read_text(Path(d), texts)) for d in docs}
    if Path(entry).exists():
        bodies[_norm(entry)] = mdlink.strip_code(mdlink.read_text(Path(entry), texts))
    orphans: list[str] = []
    for missing_path in missing:
        base = Path(missing_path).name
        if not any(
            s != missing_path and re.search(r"\]\([^)]*" + re.escape(base) + r"[^)]*\)", t)
            for s, t in bodies.items()
        ):
            orphans.append(missing_path)
    return orphans


def _cmd_reachability(args) -> int:
    wd = paths.workdir(args.workdir)
    entry = str(wd / args.entry) if not Path(args.entry).is_absolute() else args.entry
    seen = bfs(entry)
    docs: set[str] = set()
    for root in args.roots:
        docs |= all_docs(str(wd / root))
    missing = sorted(docs - seen)
    orphans = detect_orphans(missing, docs, entry) if missing else []

    payload = {
        "entry": args.entry,
        "roots": list(args.roots),
        "reachable": len(seen & docs),
        "total": len(docs),
        "unreachable": [os.path.relpath(m, wd) for m in missing],
        "orphans": [os.path.relpath(o, wd) for o in orphans],
    }
    if args.format == "json":
        out = json.dumps(payload, ensure_ascii=False, indent=2)
    else:
        out = f"entry: {args.entry}\nreachable within {' / '.join(args.roots)}: {len(seen & docs)} / {len(docs)}\n"
        if not missing:
            out += "\nno unreachable document ✓"
        else:
            out += f"\n\n=== unreachable: {len(missing)} ===\n"
            out += "\n".join("  " + os.path.relpath(m, wd) for m in missing)
            if orphans:
                out += f"\n\n=== orphans (0 references): {len(orphans)} ===\n"
                out += "\n".join("  " + os.path.relpath(o, wd) for o in orphans)
    emit(out, args, default_name("doc-reachability", args.format))
    return 1 if missing else 0


def _reg_reachability(sp: argparse._SubParsersAction) -> None:
    p = sp.add_parser("reachability", help="BFS from the entry to find unreachable documents / orphans")
    p.add_argument("--entry", default="AGENTS.md")
    p.add_argument("--roots", nargs="*", default=[".agent", "doc"],
                   help="document roots to scan (relative to WORKDIR, default .agent and doc)")
    p.add_argument("--format", choices=("text", "json"), default="text", help="output format (default text)")
    p.add_argument("--output", nargs="?", const=True, default=None,
                   help="write the result to a file; omit the path to use WORKDIR/.tmp/")
    p.set_defaults(func=_cmd_reachability)


def register(subparsers: argparse._SubParsersAction) -> None:
    p = subparsers.add_parser("doc-links", help="document link / reachability checks")
    sp = p.add_subparsers(dest="subcommand", metavar="<subcommand>")
    _reg_check(sp)
    _reg_reachability(sp)
