/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
// @vitest-environment node
// Hard red line: mismatched placeholders throw nothing, the copy just silently degrades (a dropped value, a leaked
// `{token}`, or a zh/en slot drift). Only literal keys are checked.
import type { SFCDescriptor } from "vue/compiler-sfc";
import { babelParse, parse as parseSfc } from "vue/compiler-sfc";
import { describe, expect, it } from "vitest";

import "@/i18n";
import i18n from "@/shared/i18n";

import { eachNode, readSource, relPath, walkSource } from "./scan";

const TRANSLATORS = new Set(["$t", "t"]);

const INTERPOLATION = 5;
const DIRECTIVE = 7;

interface TplNode {
  type: number;
  children?: TplNode[];
  /** Directive nodes (`:label="t(...)"`) live here, not in `children`. */
  props?: TplNode[];
  content?: string | { content?: string };
  exp?: { content?: string };
  loc?: { start: { line: number } };
}

interface Node {
  type: string;
  name?: string;
  value?: unknown;
  property?: Node;
  properties?: Node[];
  arguments?: Node[];
  callee?: Node;
  key?: Node;
  loc?: { start: { line: number } };
}

interface CallSite {
  at: string;
  key: string;
  /** Top-level param names; `null` = passed something non-literal (spread / variable) → skip. */
  params: string[] | null;
}

function placeholders(message: string): Set<string> {
  return new Set([...message.matchAll(/\{([a-zA-Z0-9_]+)\s*(?:,|\})/g)].map(m => m[1]!));
}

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

// Merged runtime trees: shared + business messages, exactly what `t()` resolves against.
function messagesOf(locale: string): Map<string, string> {
  const out = new Map<string, string>();
  flatten(i18n.global.getLocaleMessage(locale), "", out);
  return out;
}

function identifierOf(node: Node | undefined): string | undefined {
  if (!node) {
    return undefined;
  }
  if (node.type === "Identifier") {
    return node.name;
  }
  if (node.type === "StringLiteral" && typeof node.value === "string") {
    return node.value;
  }
  return undefined;
}

// Top-level keys of the params object; `null` when it is not a plain object literal.
function paramsOf(argument: Node | undefined): string[] | null {
  if (!argument || argument.type !== "ObjectExpression") {
    return null;
  }
  const names: string[] = [];
  for (const prop of argument.properties ?? []) {
    if (prop.type === "SpreadElement") {
      return null;
    }
    const name = identifierOf(prop.key);
    if (!name) {
      return null;
    }
    names.push(name);
  }
  return names;
}

// `t("literal.key", {...})` / `i18n.global.t(...)` with statically readable arguments.
function callOf(node: Node): { key: string; params: string[] | null } | undefined {
  if (node.type !== "CallExpression") {
    return undefined;
  }
  const callee = node.callee;
  const calleeName =
    callee?.type === "Identifier"
      ? callee.name
      : callee?.type === "MemberExpression"
        ? identifierOf(callee.property)
        : undefined;
  if (!calleeName || !TRANSLATORS.has(calleeName)) {
    return undefined;
  }
  const [keyArg, paramsArg] = node.arguments ?? [];
  if (keyArg?.type !== "StringLiteral" || typeof keyArg.value !== "string") {
    return undefined;
  }
  // No second argument means "no params passed", not "cannot tell": that is the t("key") case the check must catch.
  return { key: keyArg.value, params: paramsArg === undefined ? [] : paramsOf(paramsArg) };
}

function collectCalls(program: Node, rel: string, lineOffset: number, out: CallSite[]): void {
  eachNode(program, raw => {
    const node = raw as Node;
    const call = callOf(node);
    if (call) {
      out.push({ at: `${rel}:${(node.loc?.start.line ?? 0) + lineOffset}`, ...call });
    }
  });
}

// An expression lifted out of the template (interpolation or directive value).
function expressionCalls(source: string, at: string, out: CallSite[]): void {
  let program: Node;
  try {
    program = babelParse(`(${source})`, { sourceType: "module", plugins: ["typescript"] }) as unknown as Node;
  } catch {
    return; // not a standalone expression → skip
  }
  eachNode(program, raw => {
    const call = callOf(raw as Node);
    if (call) {
      out.push({ at, ...call });
    }
  });
}

function templateCalls(descriptor: SFCDescriptor, rel: string, out: CallSite[]): void {
  const block = descriptor.template;
  if (!block?.ast) {
    return;
  }
  const lineOffset = block.loc.start.line - 1;
  const visit = (node: TplNode): void => {
    const at = `${rel}:${(node.loc?.start.line ?? 0) + lineOffset}`;
    const interpolation = node.type === INTERPOLATION ? node.content : undefined;
    if (typeof interpolation === "object" && interpolation?.content) {
      expressionCalls(interpolation.content, at, out);
    }
    if (node.type === DIRECTIVE && node.exp?.content) {
      expressionCalls(node.exp.content, at, out);
    }
    for (const prop of node.props ?? []) {
      visit(prop);
    }
    for (const child of node.children ?? []) {
      visit(child);
    }
  };
  visit(block.ast as unknown as TplNode);
}

function scan(): { files: number; sites: CallSite[] } {
  const files = walkSource({ include: /\.(?:ts|vue)$/ });
  const sites: CallSite[] = [];
  for (const file of files) {
    const raw = readSource(file);
    const rel = relPath(file);
    const sfc = file.endsWith(".vue") ? parseSfc(raw, { filename: file }).descriptor : undefined;
    if (sfc) {
      templateCalls(sfc, rel, sites);
    }
    const script = sfc ? (sfc.scriptSetup ?? sfc.script) : undefined;
    const code = sfc ? (script?.content ?? "") : raw;
    if (!code) {
      continue;
    }
    const lineOffset = script ? script.loc.start.line - 1 : 0;
    collectCalls(
      babelParse(code, { sourceType: "module", plugins: ["typescript"] }) as unknown as Node,
      rel,
      lineOffset,
      sites,
    );
  }
  return { files: files.length, sites };
}

describe("i18n parameter guardrails", () => {
  const zh = messagesOf("zh-CN");
  const en = messagesOf("en-US");
  const result = scan();
  const resolved = result.sites.filter(site => zh.has(site.key) && site.params !== null);

  it("missing params for placeholders", () => {
    const stray = resolved
      .filter(site => site.params!.length === 0 && placeholders(zh.get(site.key)!).size > 0)
      .map(site => `${site.at} → ${site.key} 需要 ${[...placeholders(zh.get(site.key)!)].join(", ")}`);
    expect(stray, `占位符没有值可填，文案会缺一块或漏出 {token}：\n${stray.join("\n")}`).toEqual([]);
  });

  it("extra params with no placeholders", () => {
    const stray = resolved
      .filter(site => placeholders(zh.get(site.key)!).size === 0 && site.params!.length > 0)
      .map(site => `${site.at} → ${site.key} 多传 [${site.params!.join(", ")}]`);
    expect(stray, `参数被丢弃，用户看不到这个值：\n${stray.join("\n")}`).toEqual([]);
  });

  it("param names match placeholders", () => {
    const stray: string[] = [];
    for (const site of resolved) {
      const need = placeholders(zh.get(site.key)!);
      if (need.size === 0) {
        continue;
      }
      const given = new Set(site.params!);
      const missing = [...need].filter(name => !given.has(name));
      const extra = [...given].filter(name => !need.has(name));
      if (missing.length > 0 || extra.length > 0) {
        stray.push(`${site.at} → ${site.key} 缺 [${missing.join(", ")}] 多 [${extra.join(", ")}]`);
      }
    }
    expect(stray, `参数名对不上占位符：\n${stray.join("\n")}`).toEqual([]);
  });

  it("zh and en placeholders match", () => {
    const stray: string[] = [];
    for (const [key, message] of zh) {
      const translated = en.get(key);
      if (translated === undefined) {
        continue;
      }
      const a = [...placeholders(message)].sort();
      const b = [...placeholders(translated)].sort();
      if (a.join("|") !== b.join("|")) {
        stray.push(`${key}: zh [${a.join(", ")}] vs en [${b.join(", ")}]`);
      }
    }
    expect(stray, `两个语言的占位符不一致，切换语言会丢值：\n${stray.join("\n")}`).toEqual([]);
  });

  it("scan parses many literal calls", () => {
    expect(result.files).toBeGreaterThan(100);
    expect(resolved.length).toBeGreaterThan(300);
    expect(en.size).toBeGreaterThan(1000);
    const fixture = parseSfc(
      `<template><div :title="t('a.b', { user })">{{ t("a.c") }}</div></template><script setup lang="ts">
        const x = t("a.d", { count: n });
      </script>`,
      { filename: "fixture.vue" },
    ).descriptor;
    const calls: CallSite[] = [];
    templateCalls(fixture, "fixture.vue", calls);
    const script = fixture.scriptSetup!.content;
    collectCalls(
      babelParse(script, { sourceType: "module", plugins: ["typescript"] }) as unknown as Node,
      "fixture.vue",
      0,
      calls,
    );
    expect(calls.map(call => [call.key, call.params])).toEqual([
      ["a.b", ["user"]],
      ["a.c", []],
      ["a.d", ["count"]],
    ]);
  });
});
