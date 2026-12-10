#!/usr/bin/env python3
"""JaCoCo report parsing."""
from __future__ import annotations

import xml.etree.ElementTree as ET
from pathlib import Path

from lib import paths

METRICS = ("instruction", "branch", "line", "method", "class")
COUNTER_TYPES = {
    "INSTRUCTION": "instruction",
    "BRANCH": "branch",
    "LINE": "line",
    "METHOD": "method",
    "CLASS": "class",
}
REPORT_RELPATH = "build/reports/jacoco/test/jacocoTestReport.xml"
REPORT_GLOB = f"*/{REPORT_RELPATH}"
# The directory name is not the Gradle project name: libci-integration-modules/<name> is still
# :libci-<name> (see the integration() helper in settings.gradle), so reports key on the project name.
NESTED_MODULES_DIR = "libci-integration-modules"
NESTED_REPORT_GLOB = f"{NESTED_MODULES_DIR}/*/{REPORT_RELPATH}"
TOTAL_KEY = "TOTAL"

__all__ = [
    "METRICS",
    "COUNTER_TYPES",
    "REPORT_RELPATH",
    "REPORT_GLOB",
    "NESTED_MODULES_DIR",
    "NESTED_REPORT_GLOB",
    "TOTAL_KEY",
    "discover_reports",
    "resolve_inputs",
    "module_of",
    "module_dir",
    "read_counters",
    "counters_of",
    "percent",
    "sum_counters",
    "source_path",
]


def _root(root: Path | None) -> Path:
    return Path(root) if root is not None else paths.workdir()


def discover_reports(root: Path | None = None) -> list[Path]:
    root = _root(root)
    return sorted([*root.glob(REPORT_GLOB), *root.glob(NESTED_REPORT_GLOB)])


def resolve_inputs(items, root: Path | None = None) -> list[Path]:
    root = _root(root)
    found: list[Path] = []
    for item in items:
        p = Path(item)
        if p.suffix == ".xml":
            found.append(p)
        else:
            direct = sorted((root / item).glob(REPORT_RELPATH))
            if direct:
                found.extend(direct)
            else:
                found.extend(sorted((root / NESTED_MODULES_DIR / item.removeprefix("libci-"))
                                    .glob(REPORT_RELPATH)))
    return found


def module_of(report: Path, root: Path | None = None) -> str:
    root = _root(root)
    try:
        parts = report.resolve().relative_to(root).parts
        if len(parts) > 1 and parts[0] == NESTED_MODULES_DIR:
            return f"libci-{parts[1]}"
        return parts[0]
    except ValueError:
        parents = report.parents
        return parents[4].name if len(parents) > 4 else report.stem


def counters_of(element) -> dict[str, tuple[int, int]]:
    """Convert `<counter>` children to `{metric: (covered, total)}`."""
    counters: dict[str, tuple[int, int]] = {}
    for counter in element.findall("counter"):
        metric = COUNTER_TYPES.get(counter.get("type", ""))
        if metric is None:
            continue
        missed = int(counter.get("missed", 0))
        covered = int(counter.get("covered", 0))
        counters[metric] = (covered, missed + covered)
    return counters


def read_counters(report: Path) -> dict[str, tuple[int, int]]:
    return counters_of(ET.parse(report).getroot())


def percent(counters: dict[str, tuple[int, int]]) -> dict[str, float]:
    return {
        metric: (round(covered / total * 100, 1) if total else 100.0)
        for metric, (covered, total) in counters.items()
    }


def sum_counters(rows: dict[str, dict[str, tuple[int, int]]]) -> dict[str, tuple[int, int]]:
    # Percentages cannot be averaged: sum covered / total instead.
    total: dict[str, tuple[int, int]] = {}
    for counters in rows.values():
        for metric, (covered, all_lines) in counters.items():
            covered_sum, total_sum = total.get(metric, (0, 0))
            total[metric] = (covered_sum + covered, total_sum + all_lines)
    return total


def module_dir(module: str, root: Path | None = None) -> Path:
    """Top-level `libci-*` directory first, then `libci-integration-modules/<name>`."""
    root = _root(root)
    direct = root / module
    if direct.is_dir():
        return direct
    return root / NESTED_MODULES_DIR / module.removeprefix("libci-")


def source_path(module: str, package: str, file_name: str, root: Path | None = None) -> Path:
    root = _root(root)
    return module_dir(module, root) / "src/main/java" / package.replace(".", "/") / file_name
