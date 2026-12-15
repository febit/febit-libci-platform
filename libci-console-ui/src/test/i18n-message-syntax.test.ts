/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
// @vitest-environment node
// Hard red line: a syntax error silently falls back to the key or an empty string at runtime, so the gate parses
// every message with the same compiler vue-i18n uses (@intlify/message-compiler).
import type { CompileError } from "@intlify/message-compiler";
import { baseCompile } from "@intlify/message-compiler";
import { describe, expect, it } from "vitest";

import { localeModules } from "./localeModules";

// Collect "dotted key → message text"; non-string leaves never reach the compiler.
function collectMessages(obj: unknown, prefix = ""): Array<[string, string]> {
  if (obj === null || typeof obj !== "object") {
    return [];
  }
  return Object.entries(obj as Record<string, unknown>).flatMap(([k, v]) => {
    const key = prefix ? `${prefix}.${k}` : k;
    if (typeof v === "string") {
      return [[key, v] as [string, string]];
    }
    if (v !== null && typeof v === "object") {
      return collectMessages(v, key);
    }
    return [];
  });
}

// Collect compile errors through the same compile path as runtime (non-JIT).
function syntaxErrors(source: string): string[] {
  const errors: CompileError[] = [];
  baseCompile(source, { onError: e => errors.push(e) });
  return errors.map(e => String(e.message));
}

describe("i18n message syntax", () => {
  it.each(localeModules)("$label messages all compile", ({ messages }) => {
    const broken = collectMessages(messages)
      .map(([key, value]) => {
        const errors = syntaxErrors(value);
        return errors.length ? `${key}: ${JSON.stringify(value)} → ${errors.join("; ")}` : null;
      })
      .filter((line): line is string => line !== null);
    expect(broken, `以下词条存在语法错误（运行时会静默回退成键名）：\n${broken.join("\n")}`).toEqual([]);
  });

  it("scan covers all message modules", () => {
    expect(localeModules.length).toBeGreaterThan(10);
    const total = localeModules.reduce((n, m) => n + collectMessages(m.messages).length, 0);
    expect(total).toBeGreaterThan(300);
  });
});
