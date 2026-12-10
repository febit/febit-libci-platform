/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
// Entries below minLevel are dropped.
type LogLevel = "debug" | "info" | "warn" | "error";

const RANK: Record<LogLevel, number> = { debug: 0, info: 1, warn: 2, error: 3 };

const configured = (import.meta.env.VITE_LOG_LEVEL as string | undefined)?.toLowerCase();
const minLevel: LogLevel =
  configured && configured in RANK ? (configured as LogLevel) : import.meta.env.DEV ? "debug" : "warn";

function emit(level: LogLevel, module: string, msg: unknown, rest: unknown[]): void {
  if (RANK[level] < RANK[minLevel]) {
    return;
  }

  console[level](`[${module}]`, msg, ...rest);
}

export const logger = {
  debug: (module: string, msg: unknown, ...rest: unknown[]) => emit("debug", module, msg, rest),
  info: (module: string, msg: unknown, ...rest: unknown[]) => emit("info", module, msg, rest),
  warn: (module: string, msg: unknown, ...rest: unknown[]) => emit("warn", module, msg, rest),
  error: (module: string, msg: unknown, ...rest: unknown[]) => emit("error", module, msg, rest),
};

export type { LogLevel };
