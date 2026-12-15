/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { oklch, wcagContrast } from "culori";
import { describe, expect, it } from "vitest";
import { AVATAR_PALETTES, avatarColors, avatarText } from "./avatarColors";

const SAMPLES = [
  "demo",
  "libci",
  "ci-platform",
  "前端项目",
  "alice",
  "bob",
  "space/foo",
  "a",
  "my-project",
  "terraform-infra",
  "web-console",
  "runner-coordinator",
  "auth-service",
  "workflow-engine",
  "base-module",
  "console-module",
  "数据库迁移",
  "数据平台",
  "release/1.2.3",
  "2026-annual",
];

describe("avatarColors", () => {
  describe("fallback", () => {
    it("empty/blank name uses first palette entry", () => {
      const a = avatarColors("");
      const b = avatarColors("   ");
      expect(a).toEqual(b);
      expect(a.color).toBeTruthy();
      expect(a.backgroundColor).toBeTruthy();
    });
  });

  describe("determinism", () => {
    it("same name gives same colors", () => {
      for (const name of SAMPLES) {
        expect(avatarColors(name)).toEqual(avatarColors(name));
      }
    });
  });

  describe("contrast", () => {
    it("every palette entry meets WCAG AA (>=4.5)", () => {
      for (const theme of ["light", "dark"] as const) {
        for (const c of AVATAR_PALETTES[theme]) {
          const contrast = wcagContrast(c.color, c.backgroundColor);
          expect(contrast, `[${theme}] ${c.color}/${c.backgroundColor}`).toBeGreaterThanOrEqual(4.5);
        }
      }
    });
  });

  describe("palette tone", () => {
    it("background stays low-chroma", () => {
      for (const theme of ["light", "dark"] as const) {
        for (const c of AVATAR_PALETTES[theme]) {
          expect(oklch(c.backgroundColor)?.c, `[${theme}] ${c.backgroundColor}`).toBeLessThanOrEqual(0.12);
        }
      }
    });
  });

  describe("distribution", () => {
    it("sample names produce varied backgrounds", () => {
      const bgs = new Set(SAMPLES.map(n => avatarColors(n).backgroundColor));
      expect(bgs.size).toBeGreaterThan(6);
    });

    it("palette size stays small", () => {
      expect(AVATAR_PALETTES.light.length).toBeGreaterThanOrEqual(12);
      expect(AVATAR_PALETTES.light.length).toBeLessThanOrEqual(14);
      expect(AVATAR_PALETTES.dark.length).toBeGreaterThanOrEqual(12);
      expect(AVATAR_PALETTES.dark.length).toBeLessThanOrEqual(14);
    });

    it("both themes share one foreground", () => {
      const colors = new Set([...AVATAR_PALETTES.light, ...AVATAR_PALETTES.dark].map(c => c.color));
      expect(colors.size).toBe(1);
    });
  });

  describe("themes", () => {
    it("dark differs from light", () => {
      for (const name of SAMPLES.slice(0, 4)) {
        expect(avatarColors(name, "dark")).not.toEqual(avatarColors(name, "light"));
      }
    });
  });
});

describe("avatarText", () => {
  it("empty/blank name falls back to ?", () => {
    expect(avatarText("")).toBe("?");
    expect(avatarText("   ")).toBe("?");
  });

  it("multi-word name uses initials (≤3)", () => {
    expect(avatarText("alice bob")).toBe("AB");
    expect(avatarText("alice bob carol")).toBe("ABC");
    expect(avatarText("li ci platform")).toBe("LCP");
    expect(avatarText("alice bob carol dave")).toBe("ABC");
  });

  it("hyphen/underscore/dot split words", () => {
    expect(avatarText("ci-platform")).toBe("CP");
    expect(avatarText("my_project_name")).toBe("MPN");
    expect(avatarText("v1.2.3")).toBe("V23");
  });

  it("word/CJK takes first 2 chars: first upper, second lower", () => {
    expect(avatarText("demo")).toBe("De");
    expect(avatarText("libci")).toBe("Li");
    expect(avatarText("alice")).toBe("Al");
    expect(avatarText("前端项目")).toBe("前端");
    expect(avatarText("数据库迁移")).toBe("数据");
  });

  it("single char keeps uppercase first", () => {
    expect(avatarText("a")).toBe("A");
  });

  it("multi-word initials stay uppercase", () => {
    expect(avatarText("alice bob")).toBe("AB");
    expect(avatarText("li ci platform")).toBe("LCP");
  });
});
