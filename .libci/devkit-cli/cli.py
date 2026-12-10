#!/usr/bin/env python3
"""devkit entry point and dispatcher.

Subcommands are discovered: any module under commands/ exposing `register(subparsers)` is
registered, so this file needs no change. `help` needs the whole tree, hence registered here.
"""
from __future__ import annotations

import argparse
import importlib
import pkgutil
import sys
from pathlib import Path

import commands as commands_pkg
from lib import paths


def _discover(subparsers: argparse._SubParsersAction) -> None:
    for mod in pkgutil.iter_modules(commands_pkg.__path__):
        if mod.name.startswith("_"):
            continue
        module = importlib.import_module(f"commands.{mod.name}")
        register = getattr(module, "register", None)
        if callable(register):
            register(subparsers)


def _subcommands(parser: argparse.ArgumentParser) -> dict[str, argparse.ArgumentParser]:
    for action in parser._actions:
        if isinstance(action, argparse._SubParsersAction):
            return action.choices
    return {}


def _help_target(parser: argparse.ArgumentParser, path: list[str]) -> argparse.ArgumentParser | None:
    for name in path:
        subs = _subcommands(parser)
        if name not in subs:
            return None
        parser = subs[name]
    return parser


def _render_help(parser: argparse.ArgumentParser, path: list[str]) -> int:
    target = _help_target(parser, path)
    if target is None:
        print(f"devkit: unknown command path: {' '.join(path)}", file=sys.stderr)
        parser.print_help(file=sys.stderr)
        return 2
    target.print_help()
    return 0


def _install_usage_help(parser: argparse.ArgumentParser) -> None:
    """Install a default action that prints this level's usage when no subcommand is given."""
    subs = _subcommands(parser)
    if not subs:
        return

    def usage_error(_args) -> int:
        parser.print_help()
        return 2

    parser.set_defaults(func=usage_error)
    for sub in subs.values():
        _install_usage_help(sub)


def _build_parser() -> argparse.ArgumentParser:
    parser = argparse.ArgumentParser(
        prog="devkit",
        description="devkit: coverage gate, document link / reachability checks",
    )
    parser.add_argument(
        "--workdir", type=Path, default=None,
        help="project root (WORKDIR); auto-detected by default (nearest ancestor holding .agent or .git)",
    )
    subparsers = parser.add_subparsers(dest="command", metavar="<command>")
    _discover(subparsers)

    help_parser = subparsers.add_parser("help", help="show usage for a command (same as appending -h)")
    help_parser.add_argument(
        "path", nargs="*", metavar="<command>",
        help="command path, e.g. `coverage check`; omit to print top-level usage",
    )

    def render_help(args) -> int:
        return _render_help(parser, args.path)

    help_parser.set_defaults(func=render_help)
    _install_usage_help(parser)
    return parser


def main() -> int:
    parser = _build_parser()
    args = parser.parse_args()
    func = getattr(args, "func", None)
    if func is None:
        parser.print_help()
        return 2
    try:
        return func(args)
    except paths.WorkdirNotFound as e:
        print(f"devkit: {e}", file=sys.stderr)
        return 2


if __name__ == "__main__":
    raise SystemExit(main())
