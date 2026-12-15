/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
// @vitest-environment node
// Hard red line: a missing literal key silently falls back to the key itself, the easiest regression to introduce
// quietly when adding copy. Only static literals are audited.
import { describe, expect, it } from "vitest";

import { localeModules } from "./localeModules";
import { readSource, relPath, walkSource } from "./scan";

function collectKeys(obj: unknown, prefix = ""): string[] {
  if (obj === null || typeof obj !== "object") {
    return [];
  }
  return Object.entries(obj as Record<string, unknown>).flatMap(([k, v]) => {
    const key = prefix ? `${prefix}.${k}` : k;
    return v !== null && typeof v === "object" ? collectKeys(v, key) : [key];
  });
}

// Matches `t('x')` / `$t('x')` / `tc('x')` / `i18n.global.t('x')` where the first argument is a dotted literal.
const USAGE_RE = /(?:i18n\.global\.t|i18n\.t|\$t|tc|(?<![\w.$])t)\s*\(\s*(['"])([\w.-]+)\1/g;

interface Usage {
  key: string;
  at: string;
}

function collectUsages(): Usage[] {
  const files = walkSource({ include: /\.(?:ts|vue)$/ });
  const out: Usage[] = [];

  for (const file of files) {
    const raw = readSource(file);
    const rel = relPath(file);
    USAGE_RE.lastIndex = 0;
    for (let m = USAGE_RE.exec(raw); m !== null; m = USAGE_RE.exec(raw)) {
      const key = m[2]!;
      if (!key.includes(".")) {
        continue;
      } // Non-namespace keys (bare text / short codes) are not audited
      const line = raw.slice(0, m.index).split("\n").length;
      out.push({ key, at: `${rel}:${line}` });
    }
  }
  return out;
}

// Business modules export "namespace content", so every key needs the namespace prefix (added in index.ts).
function namespaced(ns: string, mod: unknown): string[] {
  return collectKeys(mod).map(k => `${ns}.${k}`);
}

// Known keys for one locale (business namespaces prefixed, shared unprefixed).
function knownKeys(locale: string): Set<string> {
  return new Set(
    localeModules
      .filter(m => m.locale === locale)
      .flatMap(m => (m.namespace === "shared" ? collectKeys(m.messages) : namespaced(m.namespace, m.messages))),
  );
}

describe("i18n key usage audit", () => {
  const knownZh = knownKeys("zh-CN");
  const knownEn = knownKeys("en-US");

  const usages = collectUsages();

  it("all static t('a.b.c') keys exist in zh-CN", () => {
    const violations = usages.filter(u => !knownZh.has(u.key)).map(u => `${u.at} → ${u.key}`);
    expect(violations, `以下 i18n 键在 zh-CN 词条中不存在（会静默回退成键名）：\n${violations.join("\n")}`).toEqual([]);
  });

  it("same for en-US", () => {
    const violations = usages.filter(u => !knownEn.has(u.key)).map(u => `${u.at} → ${u.key}`);
    expect(violations, `以下 i18n 键在 en-US 词条中不存在：\n${violations.join("\n")}`).toEqual([]);
  });

  it("scan finds many call sites", () => {
    expect(usages.length).toBeGreaterThan(100);
    expect(knownZh.size).toBeGreaterThan(100);
  });
});
