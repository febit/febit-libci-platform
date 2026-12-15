/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
// @vitest-environment node
// Hard red line: a media query judges the viewport, not the layout width — below the 1280px floor the canvas is
// still 1280px, so no narrow breakpoint may be introduced.
import { describe, expect, it } from "vitest";
import { parse as parseSfc } from "vue/compiler-sfc";

import { readSource, relPath, walkSource } from "./scan";

const FLOOR_PX = 1280;

function stylesOf(file: string, raw: string): string[] {
  if (!file.endsWith(".vue")) {
    return [raw];
  }
  const { descriptor } = parseSfc(raw, { filename: file });
  return descriptor.styles.map(block => block.content);
}

// Comments go first: global.css quotes the banned form in the comment above its `html` rule.
function stripComments(css: string): string {
  return css.replace(/\/\*[\s\S]*?\*\//g, "");
}

// Preludes of all `@media` at-rules, i.e. everything between `@media` and the opening brace.
function mediaPreludes(css: string): string[] {
  const out: string[] = [];
  const re = /@media\b([^{;]*)\{/g;
  let match: RegExpExecArray | null;
  while ((match = re.exec(css)) !== null) {
    out.push(match[1]!.trim());
  }
  return out;
}

// Narrow-width adaptation written either as `(max-width: …)` or as the range form `(width <= …)`.
const NARROW = /max-width|width\s*<=?\s*\d/;

function collectStyleSources(): Array<{ file: string; css: string }> {
  const files = walkSource({ include: /\.(?:css|vue)$/ });
  const out: Array<{ file: string; css: string }> = [];
  for (const file of files) {
    // Only stylesheets are scanned: a `.vue` script / template may quote the banned form and cause a false positive.
    for (const css of stylesOf(file, readSource(file))) {
      out.push({ file: relPath(file), css: stripComments(css) });
    }
  }
  return out;
}

describe("1280px layout floor guardrails", () => {
  const sources = collectStyleSources();

  it("global.css sets html{min-width:1280px}", () => {
    const globalCss = sources.find(source => source.file === "styles/global.css");
    expect(globalCss, "找不到 src/styles/global.css").toBeDefined();
    const rule = new RegExp(String.raw`\bhtml\s*\{[^}]*min-width:\s*${FLOOR_PX}px`);
    expect(
      rule.test(globalCss!.css),
      `src/styles/global.css 缺少 html { min-width: ${FLOOR_PX}px }：低于底线时画布会被压窄，页面按 ≥${FLOOR_PX}px 的排版假设全部失效`,
    ).toBe(true);
  });

  it("no narrow-screen viewport breakpoints", () => {
    const violations: string[] = [];
    for (const { file, css } of sources) {
      for (const prelude of mediaPreludes(css)) {
        if (NARROW.test(prelude)) {
          violations.push(`${file} → @media ${prelude}`);
        }
      }
    }
    expect(
      violations,
      `禁止窄屏断点；窄窗的处理是 1280px 画布 + 横向滚动（spec-libci-ui 一.15）：\n${violations.join("\n")}`,
    ).toEqual([]);
  });

  it("scan reads style sources and @media", () => {
    expect(sources.length).toBeGreaterThan(100);
    expect(sources.some(source => mediaPreludes(source.css).length > 0)).toBe(true);
  });
});
