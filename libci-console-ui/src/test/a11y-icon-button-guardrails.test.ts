/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
// @vitest-environment node
// Hard red line: a missing accessible name raises nothing at runtime, so this scan is the only thing that can
// flag it. Miss rather than false-positive: a non-icon element child counts as content.
import { join } from "node:path";
import type { SFCDescriptor } from "vue/compiler-sfc";
import { parse as parseSfc } from "vue/compiler-sfc";
import { describe, expect, it } from "vitest";

import { readSource, relPath, SRC, walkSource } from "./scan";

// Vue template node types (subset of @vue/compiler-core's NodeTypes).
const ELEMENT = 1;
const TEXT = 2;
const INTERPOLATION = 5;
const ATTRIBUTE = 6;
const DIRECTIVE = 7;

const NAME_PROPS = new Set(["aria-label", "confirm-title", "label", "title", "tooltip"]);

const WATCHED = new Set(["ActionButton", "NButton"]);

const ICON_COMPONENT = /^Icon[A-Z]/;

interface TplProp {
  type: number;
  name?: string;
  arg?: { content?: string };
}

interface TplNode {
  type: number;
  tag?: string;
  props?: TplProp[];
  children?: TplNode[];
  content?: string | { content?: string };
  loc?: { start: { line: number } };
}

interface Hit {
  at: string;
  detail: string;
}

function astOf(descriptor: SFCDescriptor): { root?: TplNode; lineOffset: number } {
  const block = descriptor.template;
  if (!block?.ast) {
    return { root: undefined, lineOffset: 0 };
  }
  return { root: block.ast as unknown as TplNode, lineOffset: block.loc.start.line - 1 };
}

function propNames(node: TplNode): Set<string> {
  const names = new Set<string>();
  for (const prop of node.props ?? []) {
    if (prop.type === ATTRIBUTE && prop.name) {
      names.add(prop.name);
    }
    if (prop.type === DIRECTIVE && prop.arg?.content) {
      names.add(prop.arg.content);
    }
  }
  return names;
}

// Same names for failure messages, with bound ones shown as written (`:icon`).
function propLabels(node: TplNode): string[] {
  return (node.props ?? []).flatMap(prop => {
    if (prop.type === ATTRIBUTE && prop.name) {
      return [prop.name];
    }
    if (prop.type === DIRECTIVE && prop.arg?.content) {
      return [prop.name === "bind" ? `:${prop.arg.content}` : `v-${prop.name}:${prop.arg.content}`];
    }
    return [];
  });
}

function textContent(node: TplNode | undefined): string {
  if (!node) {
    return "";
  }
  if (node.type === TEXT) {
    return typeof node.content === "string" ? node.content : "";
  }
  return (node.children ?? []).map(child => textContent(child)).join("");
}

// True when nothing readable is rendered inside: no text, no interpolation, only icon components.
function lacksContent(children: TplNode[]): boolean {
  return children.every(child => {
    if (child.type === TEXT) {
      return textContent(child).trim() === "";
    }
    if (child.type === INTERPOLATION) {
      return false;
    }
    if (child.type === ELEMENT) {
      return ICON_COMPONENT.test(child.tag ?? "") || child.tag === "component";
    }
    return true;
  });
}

function eachElement(node: TplNode, visit: (node: TplNode) => void): void {
  if (node.type === ELEMENT) {
    visit(node);
  }
  for (const child of node.children ?? []) {
    eachElement(child, visit);
  }
}

function collect(rel: string, descriptor: SFCDescriptor): Hit[] {
  const { root, lineOffset } = astOf(descriptor);
  if (!root) {
    return [];
  }
  const hits: Hit[] = [];
  eachElement(root, node => {
    const tag = node.tag ?? "";
    if (!WATCHED.has(tag)) {
      return;
    }
    const names = propNames(node);
    if ([...NAME_PROPS].some(name => names.has(name))) {
      return;
    }
    if (!lacksContent(node.children ?? [])) {
      return;
    }
    const line = (node.loc?.start.line ?? 0) + lineOffset;
    hits.push({
      at: `${rel}:${line}`,
      detail: `<${tag} ${propLabels(node).join(" ")}>`,
    });
  });
  return hits;
}

interface ScanResult {
  scanned: number;
  buttons: number;
  iconButtons: number;
  violations: Hit[];
}

function scan(): ScanResult {
  const files = walkSource({ include: /\.vue$/ });
  let buttons = 0;
  let iconButtons = 0;
  const violations: Hit[] = [];
  for (const file of files) {
    const raw = readSource(file);
    const rel = relPath(file);
    const { descriptor } = parseSfc(raw, { filename: file });
    const { root } = astOf(descriptor);
    if (root) {
      eachElement(root, node => {
        const tag = node.tag ?? "";
        if (!WATCHED.has(tag)) {
          return;
        }
        buttons += 1;
        if (propNames(node).has("icon")) {
          iconButtons += 1;
        }
      });
    }
    violations.push(...collect(rel, descriptor));
  }
  return { scanned: files.length, buttons, iconButtons, violations };
}

describe("icon button accessible name guardrails", () => {
  const result = scan();

  it("icon-only buttons provide label / tooltip / aria-label / confirm-title", () => {
    const stray = result.violations.map(h => `${h.at} → ${h.detail}`);
    expect(stray, `纯图标按钮缺可访问名（屏幕阅读器只读到「按钮」）：\n${stray.join("\n")}`).toEqual([]);
  });

  it("scan walks the full template tree", () => {
    expect(result.scanned).toBeGreaterThan(100);
    expect(result.buttons).toBeGreaterThan(100);
    expect(result.iconButtons).toBeGreaterThan(50);
    const flagged = collect(
      "fixture.vue",
      fixture(`
      <div>
        <ActionButton :icon="Pencil" />
        <ActionButton :icon="Pencil" :tooltip="t('x')" />
        <ActionButton :icon="Save">保存</ActionButton>
        <NButton text><IconLucideCopy :size="14" /></NButton>
        <NButton text :title="t('x')"><IconLucideCopy :size="14" /></NButton>
      </div>
    `),
    );
    expect(flagged.map(h => h.detail)).toEqual(["<ActionButton :icon>", "<NButton text>"]);
  });
});

describe("naive control focus ring guardrails", () => {
  const globalCss = readSource(join(SRC, "styles", "global.css"));
  const marker = "/* naive controls bring their own focus style";
  const start = globalCss.indexOf(marker);
  const open = start < 0 ? -1 : globalCss.indexOf("{", start);
  const selectors =
    open < 0
      ? []
      : globalCss
          .slice(start, open)
          .replace(/^\/\*[\s\S]*?\*\//, "")
          .split(",")
          .map(s => s.trim())
          .filter(Boolean);

  it("bare .n-*:focus-visible overrides carry .libci-app prefix", () => {
    const stray = selectors.filter(s => !s.startsWith(".libci-app"));
    expect(
      stray,
      `裸 .n-* 覆盖靠源码顺序压运行时 CSS，Naive 升级后会静默出现双重焦点环：\n${stray.join("\n")}`,
    ).toEqual([]);
  });

  it("scan reads focus-suppression selectors", () => {
    expect(selectors.length).toBeGreaterThan(20);
  });
});

function fixture(template: string): SFCDescriptor {
  return parseSfc(`<template>${template}</template>`, { filename: "fixture.vue" }).descriptor;
}
