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
  describe("兜底", () => {
    it("空名称/纯空白回退色板首项（确定）", () => {
      const a = avatarColors("");
      const b = avatarColors("   ");
      expect(a).toEqual(b);
      expect(a.color).toBeTruthy();
      expect(a.backgroundColor).toBeTruthy();
    });
  });

  describe("确定性", () => {
    it("同名称同输出", () => {
      for (const name of SAMPLES) {
        expect(avatarColors(name)).toEqual(avatarColors(name));
      }
    });
  });

  describe("对比度", () => {
    it("色板每一项在亮暗主题均满足 WCAG AA（>=4.5）", () => {
      for (const theme of ["light", "dark"] as const) {
        for (const c of AVATAR_PALETTES[theme]) {
          const contrast = wcagContrast(c.color, c.backgroundColor);
          expect(contrast, `[${theme}] ${c.color}/${c.backgroundColor}`).toBeGreaterThanOrEqual(4.5);
        }
      }
    });
  });

  describe("色板气质", () => {
    it("背景色保持低彩度，列表里成片头像不形成彩虹噪点", () => {
      for (const theme of ["light", "dark"] as const) {
        for (const c of AVATAR_PALETTES[theme]) {
          expect(oklch(c.backgroundColor)?.c, `[${theme}] ${c.backgroundColor}`).toBeLessThanOrEqual(0.12);
        }
      }
    });
  });

  describe("分布", () => {
    it("样例名称产生多种背景色（hash 分散，不扎堆）", () => {
      const bgs = new Set(SAMPLES.map(n => avatarColors(n).backgroundColor));
      expect(bgs.size).toBeGreaterThan(6);
    });

    it("色板数量克制，不铺满彩虹色相", () => {
      expect(AVATAR_PALETTES.light.length).toBeGreaterThanOrEqual(12);
      expect(AVATAR_PALETTES.light.length).toBeLessThanOrEqual(14);
      expect(AVATAR_PALETTES.dark.length).toBeGreaterThanOrEqual(12);
      expect(AVATAR_PALETTES.dark.length).toBeLessThanOrEqual(14);
    });

    it("亮暗主题共用同一前景色", () => {
      const colors = new Set([...AVATAR_PALETTES.light, ...AVATAR_PALETTES.dark].map(c => c.color));
      expect(colors.size).toBe(1);
    });
  });

  describe("主题", () => {
    it("暗色派生不同于亮色", () => {
      for (const name of SAMPLES.slice(0, 4)) {
        expect(avatarColors(name, "dark")).not.toEqual(avatarColors(name, "light"));
      }
    });
  });
});

describe("avatarText", () => {
  it("空名称/纯空白回退 ?", () => {
    expect(avatarText("")).toBe("?");
    expect(avatarText("   ")).toBe("?");
  });

  it("多词名取各词首字母缩写（≤3）", () => {
    expect(avatarText("alice bob")).toBe("AB");
    expect(avatarText("alice bob carol")).toBe("ABC");
    expect(avatarText("li ci platform")).toBe("LCP");
    expect(avatarText("alice bob carol dave")).toBe("ABC");
  });

  it("连字符/下划线/点视为分词分隔符", () => {
    expect(avatarText("ci-platform")).toBe("CP");
    expect(avatarText("my_project_name")).toBe("MPN");
    expect(avatarText("v1.2.3")).toBe("V23");
  });

  it("单词/中文取前 2 字符：首字母大写、第二个字母小写", () => {
    expect(avatarText("demo")).toBe("De");
    expect(avatarText("libci")).toBe("Li");
    expect(avatarText("alice")).toBe("Al");
    expect(avatarText("前端项目")).toBe("前端");
    expect(avatarText("数据库迁移")).toBe("数据");
  });

  it("单字符名称仅保留首字母大写", () => {
    expect(avatarText("a")).toBe("A");
  });

  it("多词缩写保持各词首字母大写", () => {
    expect(avatarText("alice bob")).toBe("AB");
    expect(avatarText("li ci platform")).toBe("LCP");
  });
});
