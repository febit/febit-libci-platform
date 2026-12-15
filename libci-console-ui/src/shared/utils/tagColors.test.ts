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
  describe("invalid input -> NEUTRAL fallback", () => {
    it("light: parse failure uses light fallback", () => {
      expect(tagColors("not-a-color", "light")).toEqual(NEUTRAL.light);
      expect(tagColors("", "light")).toEqual(NEUTRAL.light);
    });

    it("dark: parse failure uses dark fallback", () => {
      expect(tagColors("not-a-color", "dark")).toEqual(NEUTRAL.dark);
    });

    it("malformed hex falls back", () => {
      for (const bad of ["#fff", "#d9294eaa", "d9294e", " #d9294e", "#d9294", "#gggggg"]) {
        expect(tagColors(bad, "light"), bad).toEqual(NEUTRAL.light);
        expect(tagColors(bad, "dark"), bad).toEqual(NEUTRAL.dark);
      }
    });

    it("uppercase hex matches lowercase", () => {
      expect(tagColors("#D9294E", "light")).toEqual(tagColors("#d9294e", "light"));
      expect(tagColors("#D9294E", "dark")).toEqual(tagColors("#d9294e", "dark"));
    });
  });

  describe("output format", () => {
    it("bg/color/border are re-parseable rgb strings", () => {
      for (const base of SAMPLES) {
        const r = tagColors(base, "light");
        for (const v of [r.bg, r.color, r.border]) {
          expect(v, `${base} → ${v}`).toMatch(/^rgb\(/);
          expect(parse(v)).toBeTruthy();
        }
      }
    });
  });

  describe("light: soft pale bg + original text", () => {
    it("light bg (>0.85), darker text, WCAG AA (>=4.5)", () => {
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

  describe("dark: deep bg + brighter text", () => {
    it("dark bg (<=0.36), brighter text, WCAG AA (>=4.5)", () => {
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

  describe("respects base color (keeps hue)", () => {
    it("bg and text hues match base", () => {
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

    it("different base colors give different backgrounds", () => {
      for (const theme of ["light", "dark"] as const) {
        const a = tagColors("#d9294e", theme).bg;
        const b = tagColors("#2472c8", theme).bg;
        expect(a, `[${theme}]`).not.toBe(b);
      }
    });
  });

  describe("near-gray base keeps minimal chroma", () => {
    it("text chroma >= 0.04", () => {
      for (const theme of ["light", "dark"] as const) {
        const r = tagColors("#8a8a8f", theme);
        const color = oklchOf(r.color);
        expect(color.c, `[${theme}] color=${r.color}`).toBeGreaterThanOrEqual(0.04);
      }
    });
  });

  describe("pure gray -> NEUTRAL fallback", () => {
    it("black/white/gray use neutral fallback", () => {
      for (const gray of ["#000000", "#ffffff", "#808080"]) {
        expect(tagColors(gray, "light"), gray).toEqual(NEUTRAL.light);
        expect(tagColors(gray, "dark"), gray).toEqual(NEUTRAL.dark);
      }
    });
  });

  describe("border: same hue, lightness between bg and text", () => {
    it("border hue matches base, lightness between bg/text", () => {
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

  describe("determinism", () => {
    it("same input gives same output", () => {
      for (const theme of ["light", "dark"] as const) {
        expect(tagColors("#2472c8", theme)).toEqual(tagColors("#2472c8", theme));
      }
    });
  });
});

describe("autoTagColor", () => {
  const TAGS = ["docker", "shell", "protected", "saas-linux-medium-amd64", "build", "release", "前端", "x"];

  it("same tag same color, themes differ", () => {
    for (const tag of TAGS) {
      expect(autoTagColor(tag, "light")).toEqual(autoTagColor(tag, "light"));
      expect(autoTagColor(tag, "dark"), tag).not.toEqual(autoTagColor(tag, "light"));
    }
  });

  it("blank tags share fallback", () => {
    expect(autoTagColor("", "light")).toEqual(autoTagColor("   ", "light"));
  });

  it("sample tags vary in color", () => {
    expect(new Set(TAGS.map(tag => autoTagColor(tag, "light").bg)).size).toBeGreaterThan(2);
  });

  it("derived colors meet WCAG AA in both themes", () => {
    for (const theme of ["light", "dark"] as const) {
      for (const tag of TAGS) {
        const { bg, color } = autoTagColor(tag, theme);
        expect(wcagContrast(color, bg), `[${theme}] ${tag}`).toBeGreaterThanOrEqual(4.5);
      }
    }
  });
});
