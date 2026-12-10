/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { Oklch } from "culori";
import { converter, parse, wcagContrast } from "culori";
import { describe, expect, it } from "vitest";
import { autoTagColor, NEUTRAL, tagColors } from "./tagColors";

const toOklch = converter("oklch");

function oklchOf(hex: string): Oklch {
  const p = parse(hex);
  const c = p ? toOklch(p) : null;
  if (!c) {
    throw new Error(`无法解析颜色: ${hex}`);
  }
  return c;
}

function hueDistance(a: number, b: number): number {
  const d = Math.abs(a - b) % 360;
  return d > 180 ? 360 - d : d;
}

const SAMPLES = ["#d9294e", "#2472c8", "#0dbc79", "#f0a020", "#bc3fbc", "#11a8cd"];

describe("tagColors", () => {
  describe("无效输入 → NEUTRAL 兜底", () => {
    it("light：解析失败走浅色兜底", () => {
      expect(tagColors("not-a-color", "light")).toEqual(NEUTRAL.light);
      expect(tagColors("", "light")).toEqual(NEUTRAL.light);
    });

    it("dark：解析失败走深色兜底", () => {
      expect(tagColors("not-a-color", "dark")).toEqual(NEUTRAL.dark);
    });

    it("非法格式（3/8 位 hex、无 #、前导空格、非 hex 字符）均兜底", () => {
      for (const bad of ["#fff", "#d9294eaa", "d9294e", " #d9294e", "#d9294", "#gggggg"]) {
        expect(tagColors(bad, "light"), bad).toEqual(NEUTRAL.light);
        expect(tagColors(bad, "dark"), bad).toEqual(NEUTRAL.dark);
      }
    });

    it("大写 hex 与等价小写同色", () => {
      expect(tagColors("#D9294E", "light")).toEqual(tagColors("#d9294e", "light"));
      expect(tagColors("#D9294E", "dark")).toEqual(tagColors("#d9294e", "dark"));
    });
  });

  describe("输出格式", () => {
    it("bg/color/border 均为可再解析的 rgb 字符串", () => {
      for (const base of SAMPLES) {
        const r = tagColors(base, "light");
        for (const v of [r.bg, r.color, r.border]) {
          expect(v, `${base} → ${v}`).toMatch(/^rgb\(/);
          expect(parse(v)).toBeTruthy();
        }
      }
    });
  });

  describe("light：柔和浅彩底 + 原色文字", () => {
    it("bg 浅（>0.85）、文字更深，且对比度达 WCAG AA（>=4.5）", () => {
      for (const base of SAMPLES) {
        const r = tagColors(base, "light");
        const bg = oklchOf(r.bg);
        const color = oklchOf(r.color);
        expect(bg.l, `${base} bg=${r.bg}`).toBeGreaterThan(0.85);
        expect(bg.c, `${base} bg=${r.bg}`).toBeGreaterThan(0.03);
        expect(bg.l).toBeGreaterThan(color.l);
        expect(wcagContrast(r.color, r.bg), `${base} 对比度`).toBeGreaterThanOrEqual(4.5);
      }
    });
  });

  describe("dark：深彩底 + 提亮文字", () => {
    it("bg 深（<=0.36）、文字更亮，且对比度达 WCAG AA（>=4.5）", () => {
      for (const base of SAMPLES) {
        const r = tagColors(base, "dark");
        const bg = oklchOf(r.bg);
        const color = oklchOf(r.color);
        expect(bg.l, `${base} bg=${r.bg}`).toBeLessThanOrEqual(0.36);
        expect(bg.l).toBeLessThan(color.l);
        expect(wcagContrast(r.color, r.bg), `${base} 对比度`).toBeGreaterThanOrEqual(4.5);
      }
    });
  });

  describe("尊重 base color（保留原色相）", () => {
    it("bg 与文字的色相均与原 base 色一致", () => {
      for (const base of SAMPLES) {
        const baseHue = oklchOf(base).h ?? 0;
        for (const theme of ["light", "dark"] as const) {
          const r = tagColors(base, theme);
          const bgHue = oklchOf(r.bg).h ?? 0;
          const colorHue = oklchOf(r.color).h ?? 0;
          expect(hueDistance(bgHue, baseHue), `${base} [${theme}] bg hue`).toBeLessThan(30);
          expect(hueDistance(colorHue, baseHue), `${base} [${theme}] color hue`).toBeLessThan(15);
        }
      }
    });

    it("不同 base 色得到不同背景（不混同）", () => {
      for (const theme of ["light", "dark"] as const) {
        const a = tagColors("#d9294e", theme).bg;
        const b = tagColors("#2472c8", theme).bg;
        expect(a, `[${theme}]`).not.toBe(b);
      }
    });
  });

  describe("近灰 base 色（有微弱色相）：彩度保底不抹灰", () => {
    it("文字彩度 >= 0.04（保留色相）", () => {
      for (const theme of ["light", "dark"] as const) {
        const r = tagColors("#8a8a8f", theme);
        const color = oklchOf(r.color);
        expect(color.c, `[${theme}] color=${r.color}`).toBeGreaterThanOrEqual(0.04);
      }
    });
  });

  describe("纯灰 base 色（无明确色相）→ NEUTRAL 兜底", () => {
    it("黑/白/中灰均走灰度兜底，不产出带色相的结果", () => {
      for (const gray of ["#000000", "#ffffff", "#808080"]) {
        expect(tagColors(gray, "light"), gray).toEqual(NEUTRAL.light);
        expect(tagColors(gray, "dark"), gray).toEqual(NEUTRAL.dark);
      }
    });
  });

  describe("border：同色系 + 明度介于 bg 与 text 之间", () => {
    it("色相与原 base 同系，明度严格介于 bg/text", () => {
      for (const base of SAMPLES) {
        const baseHue = oklchOf(base).h ?? 0;
        for (const theme of ["light", "dark"] as const) {
          const r = tagColors(base, theme);
          const bg = oklchOf(r.bg);
          const border = oklchOf(r.border);
          const color = oklchOf(r.color);
          expect(hueDistance(border.h ?? 0, baseHue), `${base} [${theme}] border hue`).toBeLessThan(30);
          if (theme === "light") {
            expect(bg.l).toBeGreaterThan(border.l);
            expect(border.l).toBeGreaterThan(color.l);
          } else {
            expect(bg.l).toBeLessThan(border.l);
            expect(border.l).toBeLessThan(color.l);
          }
        }
      }
    });
  });

  describe("确定性", () => {
    it("同输入同输出", () => {
      for (const theme of ["light", "dark"] as const) {
        expect(tagColors("#2472c8", theme)).toEqual(tagColors("#2472c8", theme));
      }
    });
  });
});

describe("autoTagColor", () => {
  const TAGS = ["docker", "shell", "protected", "saas-linux-medium-amd64", "build", "release", "前端", "x"];

  it("同标签同色、跨主题不同色", () => {
    for (const tag of TAGS) {
      expect(autoTagColor(tag, "light")).toEqual(autoTagColor(tag, "light"));
      expect(autoTagColor(tag, "dark"), tag).not.toEqual(autoTagColor(tag, "light"));
    }
  });

  it("空白标签走同一兜底色", () => {
    expect(autoTagColor("", "light")).toEqual(autoTagColor("   ", "light"));
  });

  it("样例标签不会产生单一颜色", () => {
    expect(new Set(TAGS.map(tag => autoTagColor(tag, "light").bg)).size).toBeGreaterThan(2);
  });

  it("派生色在亮暗主题均满足 WCAG AA", () => {
    for (const theme of ["light", "dark"] as const) {
      for (const tag of TAGS) {
        const { bg, color } = autoTagColor(tag, theme);
        expect(wcagContrast(color, bg), `[${theme}] ${tag}`).toBeGreaterThanOrEqual(4.5);
      }
    }
  });
});
