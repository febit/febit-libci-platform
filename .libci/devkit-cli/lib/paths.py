#!/usr/bin/env python3
"""Project root (WORKDIR) and scratch directory (.tmp) resolution."""
from __future__ import annotations

from pathlib import Path

__all__ = ["WorkdirNotFound", "workdir", "tmpdir"]


class WorkdirNotFound(RuntimeError):
    pass


def workdir(override: Path | str | None = None) -> Path:
    """Return `override` when given, else the nearest ancestor of this file holding `.agent` or `.git`."""
    if override is not None:
        return Path(override).resolve()
    here = Path(__file__).resolve().parent
    for cand in (here, *here.parents):
        if (cand / ".agent").is_dir() or (cand / ".git").is_dir():
            return cand
    raise WorkdirNotFound(
        "cannot locate WORKDIR (no .agent or .git found upwards); "
        "pass --workdir <project root> to devkit."
    )


def tmpdir(override: Path | str | None = None) -> Path:
    """<WORKDIR>/.tmp, created on demand."""
    p = workdir(override) / ".tmp"
    p.mkdir(parents=True, exist_ok=True)
    return p
