/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
// @vitest-environment node
// Hard red line: `ENUMS` resolves labels dynamically, so no literal-key scan sees them and the unit test uses a
// mocked translator — a missing enum message reaches the UI as a raw key with no error anywhere.
import { describe, expect, it } from "vitest";

import "@/i18n";
import { ENUMS } from "@/components/meta/enums";
import i18n, { SUPPORTED_LOCALES } from "@/shared/i18n";

const LOCALES = SUPPORTED_LOCALES;

type EnumGroup = Record<string, { label: () => string }>;

function flatten(obj: unknown, prefix: string, out: Map<string, string>): void {
  if (obj === null || typeof obj !== "object") {
    return;
  }
  for (const [key, value] of Object.entries(obj as Record<string, unknown>)) {
    const path = prefix ? `${prefix}.${key}` : key;
    if (typeof value === "string") {
      out.set(path, value);
    } else {
      flatten(value, path, out);
    }
  }
}

// `enum.*` messages of a locale, keyed without the `enum.` prefix.
function enumMessages(locale: string): Map<string, string> {
  const tree = i18n.global.getLocaleMessage(locale) as Record<string, unknown>;
  const out = new Map<string, string>();
  flatten(tree.enum, "", out);
  return out;
}

function registeredKeys(): Set<string> {
  const keys = new Set<string>();
  for (const [namespace, group] of Object.entries(ENUMS as Record<string, EnumGroup>)) {
    for (const key of Object.keys(group)) {
      keys.add(`${namespace}.${key}`);
    }
  }
  return keys;
}

describe("enum message guardrails", () => {
  const registered = registeredKeys();
  const messages = new Map(LOCALES.map(locale => [locale, enumMessages(locale)] as const));

  it("every registered enum has messages in both locales", () => {
    const stray: string[] = [];
    for (const locale of LOCALES) {
      const table = messages.get(locale)!;
      for (const key of registered) {
        if (!table.get(key)) {
          stray.push(`${locale} 缺 enum.${key}`);
        }
      }
    }
    expect(stray, `枚举项缺词条：\n${stray.join("\n")}`).toEqual([]);
  });

  it("no orphan enum messages", () => {
    const stray: string[] = [];
    for (const locale of LOCALES) {
      for (const key of messages.get(locale)!.keys()) {
        if (!registered.has(key)) {
          stray.push(`${locale} 多余 enum.${key}`);
        }
      }
    }
    expect(stray, `ENUMS 里没有对应项的词条：\n${stray.join("\n")}`).toEqual([]);
  });

  // `enum` is value display only: a field label filed under it hides from every namespace-ownership audit.
  it("enum messages have two levels: enum.{group}.{item}", () => {
    const stray: string[] = [];
    for (const locale of LOCALES) {
      for (const key of messages.get(locale)!.keys()) {
        if (key.split(".").length !== 2) {
          stray.push(`${locale} enum.${key}`);
        }
      }
    }
    expect(stray, `enum 下出现多余层级（字段文案应归 entity / feat 命名空间）：\n${stray.join("\n")}`).toEqual([]);
  });

  it("enum message values are non-empty", () => {
    const stray: string[] = [];
    for (const locale of LOCALES) {
      for (const [key, value] of messages.get(locale)!) {
        if (value.trim() === "") {
          stray.push(`${locale} enum.${key}`);
        }
      }
    }
    expect(stray, `空词条：\n${stray.join("\n")}`).toEqual([]);
  });

  it("scan covers registry and message tables", () => {
    expect(Object.keys(ENUMS).length).toBeGreaterThan(30);
    expect(registered.size).toBeGreaterThan(200);
    for (const locale of LOCALES) {
      expect(messages.get(locale)!.size).toBeGreaterThan(200);
    }
    expect(messages.get("zh-CN")!.get("online.T")).toBeTruthy();
    expect(registered.has("online.T")).toBe(true);
    expect(registered.has("online.NOT_A_KEY")).toBe(false);
  });
});
