/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
// @vitest-environment node
// Hard red line: every guardrail trusts walkSource to cover the whole src/ and relPath to yield stable paths;
// if they regress, a guardrail's own coverage self-check still passes on the files it does see.
import { describe, expect, it } from "vitest";

import { relPath, walkSource } from "./scan";

describe("walkSource 契约", () => {
  const ts = walkSource({ include: /\.ts$/ });
  const vue = walkSource({ include: /\.vue$/ });
  const styles = walkSource({ include: /\.(?:css|vue)$/ });

  it("覆盖整个 src（.ts / .vue / 样式源都有大量命中）", () => {
    expect(ts.length).toBeGreaterThan(100);
    expect(vue.length).toBeGreaterThan(100);
    expect(styles.length).toBeGreaterThan(100);
  });

  it("排除测试基础设施（src/test 目录、*.test|spec.*、*.d.ts 均不入列）", () => {
    const all = [...ts, ...vue];
    expect(all.some(f => relPath(f).startsWith("test/"))).toBe(false);
    expect(all.some(f => /\.(?:test|spec)\.(?:ts|vue)$/.test(f))).toBe(false);
    expect(all.some(f => f.endsWith(".d.ts"))).toBe(false);
  });

  it("relPath 产出稳定的 src 相对路径（无根前缀、无反斜杠）", () => {
    for (const f of ts) {
      const rel = relPath(f);
      expect(rel.startsWith("/")).toBe(false);
      expect(rel.includes("\\")).toBe(false);
    }
    expect(styles.some(f => relPath(f) === "styles/global.css")).toBe(true);
  });
});
