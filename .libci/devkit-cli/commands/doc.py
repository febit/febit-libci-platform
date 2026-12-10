#!/usr/bin/env python3
"""doc command group: check (all five document gates in one run)."""
from __future__ import annotations

import argparse
import json
import os
from pathlib import Path

from commands import doc_header, doc_links, doc_symbol, doc_table
from lib import mdlink, paths
from lib.output import default_name, emit

CHECKS = ("frontmatter", "links", "reachability", "table", "symbol")


def _result(name: str, summary: str, problems: list[str]) -> dict:
    return {"name": name, "ok": not problems, "summary": summary, "problems": problems}


def _strip_wd(text: str, wd: Path) -> str:
    prefix = str(wd) + os.sep
    return text[len(prefix):] if text.startswith(prefix) else text


def run_checks(wd: Path, skip: set[str] | None = None) -> list[dict]:
    """Run the non-skipped gates; each result carries ok / summary / problems."""
    skipped = skip or set()
    doc_files = mdlink.markdown_files([wd / ".agent", wd / "doc"])
    texts: dict[Path, str] = {}
    results: list[dict] = []

    if "frontmatter" not in skipped:
        problems = doc_header.check_headers(doc_files, texts)
        results.append(_result(
            "frontmatter", f"{len(doc_files)} files / {len(problems)} problems", problems))

    if "links" not in skipped:
        files = doc_files + ([wd / "AGENTS.md"] if (wd / "AGENTS.md").exists() else [])
        broken, anchor_bad = doc_links.check_links(files, texts)
        results.append(_result(
            "links", f"broken {len(broken)} / anchors missing {len(anchor_bad)}",
            broken + anchor_bad))

    if "reachability" not in skipped:
        entry = str(wd / "AGENTS.md")
        docs: set[str] = set()
        for root in (".agent", "doc"):
            docs |= doc_links.all_docs(str(wd / root))
        seen = doc_links.bfs(entry, texts)
        missing = sorted(docs - seen)
        results.append(_result(
            "reachability", f"reachable {len(seen & docs)} / {len(docs)}",
            [os.path.relpath(m, wd) for m in missing]))

    if "table" not in skipped:
        problems = doc_table.check_tables(doc_files, texts)
        results.append(_result(
            "table", f"{len(doc_files)} files / {len(problems)} problems", problems))

    if "symbol" not in skipped:
        problems = doc_symbol.check(doc_files, doc_symbol.source_roots(wd), texts)
        results.append(_result(
            "symbol", f"{len(doc_files)} files / {len(problems)} problems", problems))

    return results


def _format_text(wd: Path, results: list[dict]) -> str:
    lines = [f"doc gates: {len(results)}"]
    for r in results:
        lines.append(f"  {r['name']:<13}{r['summary']}")
        for problem in r["problems"]:
            lines.append("    " + _strip_wd(problem, wd))
    failed = [r["name"] for r in results if not r["ok"]]
    lines.append("")
    lines.append("failed: " + ", ".join(failed) if failed else "all passed")
    return "\n".join(lines)


def _cmd_check(args) -> int:
    wd = paths.workdir(args.workdir)
    results = run_checks(wd, set(args.skip or ()))
    if args.format == "json":
        out = json.dumps(
            {"ok": all(r["ok"] for r in results), "checks": results},
            ensure_ascii=False,
            indent=2,
        )
    else:
        out = _format_text(wd, results)
    emit(out, args, default_name("doc-check", args.format))
    return 0 if all(r["ok"] for r in results) else 1


def register(subparsers: argparse._SubParsersAction) -> None:
    p = subparsers.add_parser("doc", help="document gate aggregate")
    sp = p.add_subparsers(dest="subcommand", metavar="<subcommand>")
    check = sp.add_parser("check", help="run frontmatter / links / reachability / table / symbol at once")
    check.add_argument("--skip", nargs="*", choices=CHECKS, default=[],
                       help="checks to skip, e.g. --skip symbol")
    check.add_argument("--format", choices=("text", "json"), default="text", help="output format (default text)")
    check.add_argument("--output", nargs="?", const=True, default=None,
                       help="write the result to a file; omit the path to use WORKDIR/.tmp/")
    check.set_defaults(func=_cmd_check)
