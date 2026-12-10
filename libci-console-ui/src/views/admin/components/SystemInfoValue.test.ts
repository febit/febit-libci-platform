/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { SystemInfoItemVO } from "@/api/schema";
import { mount } from "@vue/test-utils";
import dayjs from "dayjs";
import { beforeEach, describe, expect, it, vi } from "vitest";

import { setupPinia } from "@/test-utils/pinia";
import SystemInfoValue from "@/views/admin/components/SystemInfoValue.vue";

vi.mock("vue-i18n", () => ({
  useI18n: () => ({ t: (key: string) => `T:${key}` }),
}));

const mocks = vi.hoisted(() => ({ copy: vi.fn<(text?: string) => Promise<boolean>>() }));

vi.mock("@/shared/composables/useCopyClipboard", () => ({
  useCopyClipboard: () => ({ copy: mocks.copy }),
}));

vi.mock("@/shared/i18n", async () => {
  const { mockSharedI18n } = await import("@/test-utils/i18n");
  return mockSharedI18n();
});

function itemOf(overrides: Partial<SystemInfoItemVO>): SystemInfoItemVO {
  return {
    key: "sample",
    value: "value",
    valueType: "STRING",
    sensitive: false,
    present: true,
    source: "COMPUTED",
    ...overrides,
  };
}

function mountValue(overrides: Partial<SystemInfoItemVO>) {
  return mount(SystemInfoValue, { props: { item: itemOf(overrides) } });
}

const copyButtonOf = (wrapper: ReturnType<typeof mountValue>) => wrapper.find("button.n-button");

describe("views/admin/components/SystemInfoValue（按值类型呈现）", () => {
  beforeEach(() => {
    setupPinia();
    mocks.copy.mockReset();
    mocks.copy.mockResolvedValue(true);
  });

  describe("单位换算", () => {
    it.each<[SystemInfoItemVO["valueType"], string, string]>([
      ["BYTES", "2097152", "2 MB"],
      ["BYTES", "1024", "1 KB"],
      ["DURATION", "63000", "1m3s"],
      ["PERCENT", "12.34", "12.34%"],
      ["NUMBER", "42", "42"],
      ["STRING", "plain", "plain"],
    ])("%s：%s → %s", (valueType, value, expected) => {
      expect(mountValue({ valueType, value }).text()).toBe(expected);
    });

    it.each<[SystemInfoItemVO["valueType"], string]>([
      ["BYTES", "0 B"],
      ["DURATION", "0ms"],
    ])("%s 的 0 照实呈现为 %s", (valueType, expected) => {
      expect(mountValue({ valueType, value: "0" }).text()).toBe(expected);
    });

    it("时间点（DATETIME）呈现为本地时间，而非 ISO 原样", () => {
      const w = mountValue({ valueType: "DATETIME", value: "2026-10-15T08:35:50Z" });

      expect(w.find(".libci-copyable__text").text()).toMatch(/^\d{4}-\d{2}-\d{2} \d{2}:\d{2}:\d{2}$/);
    });

    it("仅日期 / 仅时刻按形状呈现，且不给「多久以前」", () => {
      const date = mountValue({ valueType: "DATETIME", value: "2026-10-15" });
      const time = mountValue({ valueType: "DATETIME", value: "08:35:50" });

      expect(date.find(".libci-copyable__text").text()).toBe("2026-10-15");
      expect(time.find(".libci-copyable__text").text()).toBe("08:35:50");
      expect(date.find(".libci-system-info-value__relative").exists()).toBe(false);
      expect(time.find(".libci-system-info-value__relative").exists()).toBe(false);
    });

    it("过去的时间点补「多久以前」，复制仍只取绝对时间", async () => {
      const w = mountValue({ valueType: "DATETIME", value: dayjs().subtract(3, "day").toISOString() });

      expect(w.find(".libci-system-info-value__relative").text()).toContain("T:cmp.time.daysAgo");

      await copyButtonOf(w).trigger("click");

      expect(mocks.copy).toHaveBeenCalledWith(w.find(".libci-copyable__text").text());
    });

    it("未来时间点不补「多久以前」", () => {
      const w = mountValue({ valueType: "DATETIME", value: dayjs().add(2, "hour").toISOString() });

      expect(w.find(".libci-system-info-value__relative").exists()).toBe(false);
    });

    it("超过一周不重复提示", () => {
      const w = mountValue({ valueType: "DATETIME", value: dayjs().subtract(10, "day").toISOString() });

      expect(w.find(".libci-system-info-value__relative").exists()).toBe(false);
    });

    it("解析不了的形态原样透出，不吞成空", () => {
      const w = mountValue({ valueType: "DATETIME", value: "2026-10-15T08:35:50+08:00[Asia/Shanghai]" });

      expect(w.find(".libci-copyable__text").text()).toBe("2026-10-15T08:35:50+08:00[Asia/Shanghai]");
    });

    it("布尔值呈现为是否文案并带状态修饰类", () => {
      const on = mountValue({ valueType: "BOOLEAN", value: "true" });
      const off = mountValue({ valueType: "BOOLEAN", value: "false" });

      expect(on.text()).toBe("T:base.props.yes");
      expect(on.find(".libci-bool-chip--on").exists()).toBe(true);
      expect(off.text()).toBe("T:base.props.no");
      expect(off.find(".libci-bool-chip--off").exists()).toBe(true);
    });
  });

  describe("链接与多行", () => {
    it("http(s) URL 渲染为可点击链接", () => {
      const w = mountValue({ valueType: "URL", value: "https://api.example.com" });

      expect(w.find("a").attributes("href")).toBe("https://api.example.com");
      expect(w.find("a").classes()).toContain("libci-copyable__text");
    });

    it("非 http 的 URL 保持纯文本", () => {
      const w = mountValue({ valueType: "URL", value: "jdbc:postgresql://db:5432/app" });

      expect(w.find("a").exists()).toBe(false);
      expect(w.text()).toBe("jdbc:postgresql://db:5432/app");
    });

    it("多行文本按完整值换行呈现", () => {
      const w = mountValue({ valueType: "MULTILINE", value: "-Xmx512m\n-Xms256m" });
      const text = w.find(".libci-copyable__text");

      expect(text.text()).toBe("-Xmx512m\n-Xms256m");
      expect(text.classes()).toContain("libci-copyable__text--wrap");
      expect(w.find(".libci-system-info-value").attributes("data-type")).toBe("MULTILINE");
    });
  });

  describe("清单（LIST）", () => {
    const SHORT_LIST = "/a.jar\n/b.jar\n/c.jar";
    const LONG_LIST = Array.from({ length: 10 }, (_, i) => `/lib/dep-${i}.jar`).join("\n");

    it("逐行列出条目", () => {
      const w = mountValue({ valueType: "LIST", value: SHORT_LIST });

      expect(w.findAll("li").map(li => li.text())).toEqual(["/a.jar", "/b.jar", "/c.jar"]);
    });

    it("短清单不渲染筛选框与计数", () => {
      const w = mountValue({ valueType: "LIST", value: SHORT_LIST });

      expect(w.find("input").exists()).toBe(false);
      expect(w.find(".libci-system-info-value__list-count").exists()).toBe(false);
    });

    it("只有复制按钮时头部浮进清单体，有筛选框时才是独立工具行", () => {
      const short = mountValue({ valueType: "LIST", value: SHORT_LIST });
      const long = mountValue({ valueType: "LIST", value: LONG_LIST });

      expect(short.find(".libci-system-info-value__list-head--floating").exists()).toBe(true);
      expect(long.find(".libci-system-info-value__list-head--floating").exists()).toBe(false);
    });

    it("长清单按子串筛选，计数随之收敛", async () => {
      const w = mountValue({ valueType: "LIST", value: LONG_LIST });
      expect(w.find(".libci-system-info-value__list-count").text()).toBe("10 / 10");

      await w.find("input").setValue("dep-3");

      expect(w.findAll("li").map(li => li.text())).toEqual(["/lib/dep-3.jar"]);
      expect(w.find(".libci-system-info-value__list-count").text()).toBe("1 / 10");
    });

    it("空清单按缺失呈现", () => {
      expect(mountValue({ valueType: "LIST", value: "" }).text()).toBe("T:feat.systemInfo.notPresent");
    });
  });

  describe("复制", () => {
    it("复制的是所见文本（含单位换算结果）", async () => {
      const w = mountValue({ valueType: "BYTES", value: "2097152" });

      await copyButtonOf(w).trigger("click");

      expect(mocks.copy).toHaveBeenCalledWith("2 MB");
    });

    it("清单整份复制原始条目（换行分隔），不受筛选影响", async () => {
      const w = mountValue({ valueType: "LIST", value: "/a.jar\n/b.jar" });

      await copyButtonOf(w).trigger("click");

      expect(mocks.copy).toHaveBeenCalledWith("/a.jar\n/b.jar");
    });

    it.each<[string, Partial<SystemInfoItemVO>]>([
      ["隐藏项", { valueType: "SECRET", value: null, sensitive: true }],
      ["缺失项", { value: null, present: false }],
      ["布尔项", { valueType: "BOOLEAN", value: "true" }],
    ])("%s 不挂复制按钮", (_scenario, overrides) => {
      expect(copyButtonOf(mountValue(overrides)).exists()).toBe(false);
    });
  });

  describe("隐藏与缺失", () => {
    it("敏感条目只呈现隐藏标记与敏感徽标", () => {
      const w = mountValue({ valueType: "SECRET", value: null, sensitive: true });

      expect(w.text()).toContain("T:feat.systemInfo.hidden");
      expect(w.text()).toContain("T:feat.systemInfo.sensitive");
      expect(w.find(".libci-system-info-value__secret").exists()).toBe(true);
    });

    it("未标 sensitive 的 SECRET 也隐藏", () => {
      const w = mountValue({ valueType: "SECRET", value: "leaked", sensitive: false });

      expect(w.text()).toContain("T:feat.systemInfo.hidden");
      expect(w.text()).not.toContain("leaked");
    });

    it("present=false 呈现缺失占位", () => {
      const w = mountValue({ value: null, present: false });

      expect(w.text()).toBe("T:feat.systemInfo.notPresent");
    });
  });
});
