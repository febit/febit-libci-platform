/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
// @vitest-environment node
// Hard red line: stray spaces and trailing periods never fail at runtime and are invisible in review, yet they
// break button/input alignment and make a caption read like a half sentence. Only unambiguous leaf kinds are pinned.
import { describe, expect, it } from "vitest";

import { localeModules } from "./localeModules";

// English prefix labels keep the space as the separator.
const EN_SEPARATOR_LABELS = new Set([
  "entity.pipeline.props.summaryPrefix.label",
  "entity.runner.props.validUntil.label",
]);

// English abbreviation, not sentence punctuation.
const EN_ABBREVIATION_LABELS = new Set(["entity.job.props.iid.label"]);

const CAPTION_SUFFIXES = new Set(["label", "placeholder"]);

const SENTENCE_END = /[。.]$/;

interface Message {
  key: string;
  locale: string;
  text: string;
}

function flatten(obj: unknown, prefix: string, out: Message[], locale: string): void {
  if (obj === null || typeof obj !== "object") {
    return;
  }
  for (const [key, value] of Object.entries(obj as Record<string, unknown>)) {
    const path = prefix ? `${prefix}.${key}` : key;
    if (typeof value === "string") {
      out.push({ key: path, locale, text: value });
    } else {
      flatten(value, path, out, locale);
    }
  }
}

// Every leaf keyed by its absolute key (`namespace.key`, shared keys unprefixed).
function messages(): Message[] {
  const out: Message[] = [];
  for (const module of localeModules) {
    flatten(module.messages, module.namespace === "shared" ? "" : module.namespace, out, module.locale);
  }
  return out;
}

const suffixOf = (key: string): string => key.split(".").at(-1) ?? "";

describe("i18n copy formatting guardrails", () => {
  const all = messages();
  const zh = all.filter(m => m.locale === "zh-CN");
  const en = all.filter(m => m.locale === "en-US");

  it("messages have no leading or trailing spaces", () => {
    const stray = all
      .filter(m => m.text !== m.text.trim())
      .filter(m => !(m.locale === "en-US" && EN_SEPARATOR_LABELS.has(m.key)))
      .map(m => `${m.locale} ${m.key} :: ${JSON.stringify(m.text)}`);
    expect(stray, `首尾空白会在 DOM 里撑开对齐，也会让拼接结果多一个空格：\n${stray.join("\n")}`).toEqual([]);
  });

  it("labels and placeholders do not end with a period", () => {
    const stray = all
      .filter(m => CAPTION_SUFFIXES.has(suffixOf(m.key)))
      .filter(m => SENTENCE_END.test(m.text.trim()))
      .filter(m => !(m.locale === "en-US" && EN_ABBREVIATION_LABELS.has(m.key)))
      .map(m => `${m.locale} ${m.key} :: ${JSON.stringify(m.text)}`);
    expect(stray, `标签/占位符带句末句号，读起来像半句话：\n${stray.join("\n")}`).toEqual([]);
  });

  it("zh messages use full-width parentheses", () => {
    const stray = zh
      .filter(m => /[\u4E00-\u9FA5]\(|\)[\u4E00-\u9FA5]/.test(m.text))
      .map(m => `${m.locale} ${m.key} :: ${JSON.stringify(m.text)}`);
    expect(stray, `中文里的半角括号应改全角：\n${stray.join("\n")}`).toEqual([]);
  });

  it("scan covers both locales and rules catch examples", () => {
    expect(zh.length).toBeGreaterThan(1500);
    expect(en.length).toBeGreaterThan(1500);
    expect(EN_SEPARATOR_LABELS.size + EN_ABBREVIATION_LABELS.size).toBeLessThan(6);
    expect(EN_SEPARATOR_LABELS.has("entity.pipeline.props.summaryPrefix.label")).toBe(true);
    expect(CAPTION_SUFFIXES.has(suffixOf("entity.x.props.y.label"))).toBe(true);
    expect(SENTENCE_END.test("请输入名称")).toBe(false);
    expect(SENTENCE_END.test("请输入名称。")).toBe(true);
  });
});
