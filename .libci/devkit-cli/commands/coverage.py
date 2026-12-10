#!/usr/bin/env python3
"""coverage command group: check (gate) / analyze (uncovered listing)."""
from __future__ import annotations

import argparse
import json
import sys
import xml.etree.ElementTree as ET
from datetime import date
from pathlib import Path

from lib import jacoco, paths
from lib.output import default_name, emit

EPS = 0.05


def parse_min(items) -> dict[str, float]:
    thresholds: dict[str, float] = {}
    for item in items:
        metric, _, value = item.partition("=")
        metric = metric.strip().lower()
        if metric not in jacoco.METRICS or not value:
            raise ValueError(
                f"invalid threshold `{item}`, expected e.g. instruction=70 "
                f"(metrics: {'/'.join(jacoco.METRICS)})"
            )
        thresholds[metric] = float(value)
    return thresholds


def render_table(current: dict[str, dict[str, float]]) -> str:
    rows = [n for n in current if n != jacoco.TOTAL_KEY] + [jacoco.TOTAL_KEY]
    width = max([len(n) for n in rows] + [len(jacoco.TOTAL_KEY)])
    lines = [f"{'module'.ljust(width)}  " + "  ".join(f"{m:>9}" for m in jacoco.METRICS)]
    lines.append("-" * len(lines[0]))
    for name in rows:
        vals = current[name]
        cells = "  ".join(f"{vals.get(m, 0.0):>8.1f}%" for m in jacoco.METRICS)
        lines.append(f"{name.ljust(width)}  {cells}")
    return "\n".join(lines)


def judge(current, limits, missing) -> list[str]:
    failures = []
    for name, vals in current.items():
        if name == jacoco.TOTAL_KEY:
            continue
        limit = limits.get(name, {})
        for metric, value in vals.items():
            cap = limit.get(metric)
            if cap is not None and value < cap - EPS:
                failures.append(f"{name} {metric} {value:.1f}% < {cap:.1f}%")
    for name in missing:
        failures.append(f"{name}: no JaCoCo report in this run (baseline lists this module)")
    return failures


def _cmd_check(args) -> int:
    wd = paths.workdir(args.workdir)
    baseline_path = args.baseline or (Path(__file__).resolve().parents[1] / "coverage-baseline.json")
    if args.reports:
        reports = jacoco.resolve_inputs(args.reports, root=wd)
    else:
        reports = jacoco.discover_reports(root=wd)
    if not reports:
        print(f"no JaCoCo report found ({wd}/{jacoco.REPORT_GLOB})", file=sys.stderr)
        print("run ./gradlew test jacocoTestReport first", file=sys.stderr)
        return 2

    counters = {jacoco.module_of(r, root=wd): jacoco.read_counters(r) for r in reports}
    current = {name: jacoco.percent(c) for name, c in counters.items()}
    current[jacoco.TOTAL_KEY] = jacoco.percent(jacoco.sum_counters(counters))

    if args.update_baseline:
        payload = {
            "generatedAt": date.today().isoformat(),
            "note": "Coverage already reached per module / TOTAL; dropping below this file fails the gate (refresh with --update-baseline)",
            "modules": current,
        }
        baseline_path.write_text(
            json.dumps(payload, ensure_ascii=False, indent=2) + "\n", encoding="utf-8"
        )
        if args.format == "json":
            out = json.dumps(
                {"updated": True, "baseline": str(baseline_path),
                 "reportCount": len(reports), "modules": current},
                ensure_ascii=False, indent=2)
        else:
            out = (f"reports: {len(reports)}\n\n{render_table(current)}"
                   f"\n\nbaseline written: {baseline_path}")
        emit(out, args, default_name("coverage-baseline", args.format))
        return 0

    if args.min:
        try:
            thresholds = parse_min(args.min)
        except ValueError as error:
            print(f"invalid arguments: {error}", file=sys.stderr)
            return 2
        limits = {name: thresholds for name in current}
    elif baseline_path.exists():
        limits = json.loads(baseline_path.read_text(encoding="utf-8")).get("modules", {})
    else:
        if args.format == "json":
            out = json.dumps({"current": current, "failures": [], "passed": True, "note": "no-baseline"},
                             ensure_ascii=False, indent=2)
        else:
            out = (f"reports: {len(reports)}\n\nverdict: no baseline yet (report only)\n"
                   f"create one: .libci/devkit --workdir {wd} coverage check --update-baseline")
        emit(out, args, default_name("coverage-check", args.format))
        return 0

    if args.format == "text":
        head = (f"reports: {len(reports)}\n\n{render_table(current)}\n\nverdict: "
                + (f"explicit thresholds {' '.join(f'{k}={v}' for k, v in thresholds.items())}"
                   if args.min else f"baseline {baseline_path}"))
    else:
        head = None

    missing = [n for n in limits if n not in current]
    failures = judge(current, limits, missing)
    if args.format == "json":
        out = json.dumps({"current": current, "failures": failures, "passed": not failures},
                         ensure_ascii=False, indent=2)
    else:
        status = ("coverage not regressed ✓" if not failures
                  else f"{'coverage below threshold' if args.min else 'coverage regressed'}:\n"
                       + "\n".join("  " + f for f in failures))
        out = head + "\n\n" + status

    emit(out, args, default_name("coverage-check", args.format))
    return 1 if failures else 0


def _reg_check(sp: argparse._SubParsersAction) -> None:
    p = sp.add_parser("check", help="coverage gate: baseline (default) or explicit --min thresholds")
    p.add_argument("reports", nargs="*", help="JaCoCo XML paths; auto-discovered by default")
    p.add_argument("--min", nargs="+", metavar="TYPE=VALUE",
                   help="explicit thresholds (override the baseline), e.g. instruction=70 line=70")
    p.add_argument("--baseline", type=Path, help="baseline file path")
    p.add_argument("--update-baseline", action="store_true", help="rewrite the baseline from this run")
    p.add_argument("--format", choices=("text", "json"), default="text", help="output format (default text)")
    p.add_argument("--output", nargs="?", const=True, default=None,
                   help="write the result to a file; omit the path to use WORKDIR/.tmp/")
    p.set_defaults(func=_cmd_check)


class SourceFile:
    def __init__(self, path: str, counts: dict[str, tuple[int, int]]):
        self.path = path
        self.counts = counts
        self.uncovered: list[int] = []


def compress_ranges(ranges: list[int]) -> str:
    if not ranges:
        return ""
    out: list[str] = []
    start = prev = ranges[0]
    for n in ranges[1:]:
        if n == prev + 1:
            prev = n
        else:
            out.append(str(start) if start == prev else f"{start}-{prev}")
            start = prev = n
    out.append(str(start) if start == prev else f"{start}-{prev}")
    return ", ".join(out)


def read_files(reports, package_filter: str, wd: Path) -> dict[str, list[SourceFile]]:
    out: dict[str, list[SourceFile]] = {}
    for report in reports:
        module = jacoco.module_of(report, root=wd)
        # The package name sits on <package> while <sourcefile> only carries the file name.
        for package_el in ET.parse(report).getroot().findall("package"):
            package = package_el.get("name", "")
            if package_filter and package_filter not in package:
                continue
            for src in package_el.findall("sourcefile"):
                file_name = src.get("name", "")
                sf = SourceFile(f"{package}/{file_name}", jacoco.counters_of(src))
                for line in src.findall("line"):
                    if int(line.get("ci", 0)) == 0 and int(line.get("mi", 0)) > 0:
                        sf.uncovered.append(int(line.get("nr")))
                sf.uncovered.sort()
                if sf.uncovered:
                    out.setdefault(module, []).append(sf)
    return out


def _cmd_analyze(args) -> int:
    wd = paths.workdir(args.workdir)
    reports = jacoco.resolve_inputs(args.items, root=wd) if args.items else jacoco.discover_reports(root=wd)
    if not reports:
        print(f"no JaCoCo report found ({wd}/{jacoco.REPORT_GLOB})", file=sys.stderr)
        return 2

    files = read_files(reports, args.package, wd)
    lines_out: list[str] = []
    for module, srcs in files.items():
        srcs.sort(key=lambda s: -len(s.uncovered))
        lines_out.append(f"== {module}  ({len(srcs)} source files with uncovered code)")
        for sf in srcs[: args.top]:
            covered = jacoco.percent(sf.counts)
            shown = sf.uncovered[: args.lines] if args.lines > 0 else sf.uncovered
            tail = "" if args.lines <= 0 or len(sf.uncovered) <= args.lines else f" …(+{len(sf.uncovered) - args.lines})"
            lines_out.append(
                f"  {sf.path}  [{covered.get('instruction', 0):.0f}% instr] uncovered lines: {compress_ranges(shown)}{tail}"
            )
        if not srcs:
            lines_out.append("  no uncovered code")
    out = "\n".join(lines_out)
    emit(out, args, "coverage-analysis.txt")
    return 0


def _reg_analyze(sp: argparse._SubParsersAction) -> None:
    p = sp.add_parser("analyze", help="list the most-uncovered source files and line ranges per module")
    p.add_argument("items", nargs="*", help="module names or JaCoCo XML paths; all modules by default")
    p.add_argument("--top", type=int, default=20, help="files listed per module (default 20)")
    p.add_argument("--lines", type=int, default=15, help="uncovered lines shown per file, 0 = no truncation (default 15)")
    p.add_argument("--package", default="", help="only count packages whose name contains this substring")
    p.add_argument("--output", nargs="?", const=True, default=None,
                   help="write the listing to a file; omit the path to use WORKDIR/.tmp/")
    p.set_defaults(func=_cmd_analyze)


def register(subparsers: argparse._SubParsersAction) -> None:
    p = subparsers.add_parser("coverage", help="JaCoCo coverage gate / uncovered listing")
    sp = p.add_subparsers(dest="subcommand", metavar="<subcommand>")
    _reg_check(sp)
    _reg_analyze(sp)
