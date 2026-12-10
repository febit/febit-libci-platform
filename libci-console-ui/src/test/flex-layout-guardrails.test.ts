/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
// @vitest-environment node
// Hard red line: flex breaks silently (0-height collapse, dead ellipsis, a scroll container that never scrolls),
// so these structural invariants are only provable here — e.g. a wrapper between page and table collapses the table.
import { join } from "node:path";
import { describe, expect, it } from "vitest";
import { parse as parseSfc } from "vue/compiler-sfc";

import { readSource, relPath, SRC, walkSource } from "./scan";

const TABLE_PANEL = "libci-panel--table";
const PAGE = "libci-page";

interface TplProp {
  type: number;
  name?: string;
  arg?: { content?: string };
  value?: { content?: string };
  exp?: { content?: string };
}

interface TplNode {
  type: number;
  tag?: string;
  props?: TplProp[];
  children?: TplNode[];
}

// Class tokens of an element, including literals mentioned in a `:class` expression.
function classTokens(node: TplNode): string[] {
  const tokens: string[] = [];
  for (const prop of node.props ?? []) {
    if (prop.type === 6 && prop.name === "class" && prop.value?.content) {
      tokens.push(...prop.value.content.split(/\s+/).filter(Boolean));
    }
    if (prop.type === 7 && prop.name === "bind" && prop.arg?.content === "class" && prop.exp?.content) {
      tokens.push(...(prop.exp.content.match(/[A-Za-z_][\w-]*/g) ?? []));
    }
  }
  return tokens;
}

interface Violation {
  file: string;
  panel: string;
  parent: string;
}

// `<template v-if>` wrappers are transparent (they render no DOM node), so the stack matches the rendered tree.
function walkNode(node: TplNode, ancestors: TplNode[], file: string, out: Violation[]): number {
  if (node.type !== 1) {
    let scanned = 0;
    for (const child of node.children ?? []) {
      scanned += walkNode(child, ancestors, file, out);
    }
    return scanned;
  }

  let scanned = 0;
  const tokens = classTokens(node);
  if (tokens.includes(TABLE_PANEL)) {
    scanned = 1;
    const parent = [...ancestors].reverse().find(ancestor => ancestor.tag !== "template");
    const parentTokens = parent ? classTokens(parent) : [];
    if (!parentTokens.includes(PAGE)) {
      out.push({
        file,
        panel: tokens.join(" "),
        parent: parent ? `<${parent.tag} class="${parentTokens.join(" ")}">` : "(no parent element)",
      });
    }
  }

  const next = node.tag === "template" ? ancestors : [...ancestors, node];
  for (const child of node.children ?? []) {
    scanned += walkNode(child, next, file, out);
  }
  return scanned;
}

describe("flex 结构护栏", () => {
  const files = walkSource({ include: /\.vue$/ });

  it("表格塌陷：.libci-panel--table 必须是 .libci-page 的直接子元素（中间夹一层即断 flex 链）", () => {
    const violations: Violation[] = [];
    let scanned = 0;
    for (const file of files) {
      const { descriptor } = parseSfc(readSource(file), { filename: file });
      const ast = descriptor.template?.ast as unknown as TplNode | undefined;
      if (!ast) {
        continue;
      }
      scanned += walkNode(ast, [], relPath(file), violations);
    }
    expect(
      violations,
      `表格容器 flex 链断了：面板不是 .libci-page 的直接子元素，表格 flex:1 会解析成 0 高（spec-libci-ui 一.1）：\n${violations
        .map(v => `${v.file} → ${v.panel} 的父级是 ${v.parent}`)
        .join("\n")}`,
    ).toEqual([]);
    expect(scanned).toBeGreaterThan(10);
  });

  it("页面定高：两种壳（侧栏 / dashboard）下 .libci-page 都填满路由视图", () => {
    const globalCss = readSource(join(SRC, "styles", "global.css"));
    expect(
      /\.libci-main-content \.libci-page[\s\S]{0,200}\.libci-route-view > \.libci-page[\s\S]{0,80}height:\s*100%/.test(
        globalCss,
      ),
      "global.css 缺少「页面填满路由视图」规则：dashboard 布局下页面是内容高，内层 overflow:auto 全部失效",
    ).toBe(true);
    expect(
      /\.libci-page > \.libci-panel\s*\{[^}]*flex:\s*1 1 auto;[^}]*min-height:\s*0/.test(globalCss),
      "global.css 缺少 .libci-page > .libci-panel { flex:1 1 auto; min-height:0 }：面板高度链断裂，表格会塌陷",
    ).toBe(true);
    expect(
      /\.libci-page--flow\s*\{[^}]*height:\s*auto;[^}]*min-height:\s*100%/.test(globalCss),
      "global.css 缺少 .libci-page--flow 的整体滚动 opt-out：页面长度会回到 height:100%",
    ).toBe(true);
    expect(
      /\.libci-page--flow > \*\s*\{[^}]*flex:\s*0 0 auto/.test(globalCss),
      "global.css 缺少 .libci-page--flow > * { flex:0 0 auto }：子区块会被压缩裁切",
    ).toBe(true);
    expect(
      /\.libci-page--flow > \.libci-panel\s*\{[^}]*flex:\s*0 0 auto;[^}]*height:\s*auto;[^}]*overflow:\s*visible/.test(
        globalCss,
      ),
      "global.css 缺少 .libci-page--flow > .libci-panel 覆盖：面板仍继承 height:100% 与 overflow:hidden",
    ).toBe(true);
  });

  it("过渡时长统一使用 token，不再散落 0.15s / 0.2s", () => {
    const hits = walkSource({ include: /\.(?:vue|css)$/ }).flatMap(file => {
      const matches = readSource(file).match(/\b0\.(?:15|2)s\b/g);
      return matches ? [`${relPath(file)}: ${matches.join(", ")}`] : [];
    });
    expect(hits, `过渡时长请改用 --transition-fast / --transition-base：\n${hits.join("\n")}`).toEqual([]);
  });
});
