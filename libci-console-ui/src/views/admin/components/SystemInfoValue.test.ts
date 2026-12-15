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

vi.mock("vue-i18n", async importOriginal => ({
  ...(await importOriginal<typeof import("vue-i18n")>()),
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

describe("views/admin/components/SystemInfoValue (renders by value type)", () => {
  beforeEach(() => {
    setupPinia();
    mocks.copy.mockReset();
    mocks.copy.mockResolvedValue(true);
  });

  describe("unit conversion", () => {
    it.each<[SystemInfoItemVO["valueType"], string, string]>([
      ["BYTES", "2097152", "2 MB"],
      ["BYTES", "1024", "1 KB"],
      ["DURATION", "63000", "1m3s"],
      ["PERCENT", "12.34", "12.34%"],
      ["NUMBER", "42", "42"],
      ["STRING", "plain", "plain"],
    ])("%s: %s -> %s", (valueType, value, expected) => {
      expect(mountValue({ valueType, value }).text()).toBe(expected);
    });

    it.each<[SystemInfoItemVO["valueType"], string]>([
      ["BYTES", "0 B"],
      ["DURATION", "0ms"],
    ])("%s shows 0 as %s", (valueType, expected) => {
      expect(mountValue({ valueType, value: "0" }).text()).toBe(expected);
    });

    it("shows DATETIME as local time, not raw ISO", () => {
      const w = mountValue({ valueType: "DATETIME", value: "2026-10-15T08:35:50Z" });

      expect(w.find(".libci-copyable__text").text()).toMatch(/^\d{4}-\d{2}-\d{2} \d{2}:\d{2}:\d{2}$/);
    });

    it("date / time only renders as-is, no time-ago", () => {
      const date = mountValue({ valueType: "DATETIME", value: "2026-10-15" });
      const time = mountValue({ valueType: "DATETIME", value: "08:35:50" });

      expect(date.find(".libci-copyable__text").text()).toBe("2026-10-15");
      expect(time.find(".libci-copyable__text").text()).toBe("08:35:50");
      expect(date.find(".libci-system-info-value__relative").exists()).toBe(false);
      expect(time.find(".libci-system-info-value__relative").exists()).toBe(false);
    });

    it("past time shows time-ago, copy uses absolute", async () => {
      const w = mountValue({ valueType: "DATETIME", value: dayjs().subtract(3, "day").toISOString() });

      expect(w.find(".libci-system-info-value__relative").text()).toContain("T:cmp.time.daysAgo");

      await copyButtonOf(w).trigger("click");

      expect(mocks.copy).toHaveBeenCalledWith(w.find(".libci-copyable__text").text());
    });

    it("future time shows no time-ago", () => {
      const w = mountValue({ valueType: "DATETIME", value: dayjs().add(2, "hour").toISOString() });

      expect(w.find(".libci-system-info-value__relative").exists()).toBe(false);
    });

    it("over a week shows no hint", () => {
      const w = mountValue({ valueType: "DATETIME", value: dayjs().subtract(10, "day").toISOString() });

      expect(w.find(".libci-system-info-value__relative").exists()).toBe(false);
    });

    it("unparseable value renders as-is", () => {
      const w = mountValue({ valueType: "DATETIME", value: "2026-10-15T08:35:50+08:00[Asia/Shanghai]" });

      expect(w.find(".libci-copyable__text").text()).toBe("2026-10-15T08:35:50+08:00[Asia/Shanghai]");
    });

    it("boolean shows yes/no with state class", () => {
      const on = mountValue({ valueType: "BOOLEAN", value: "true" });
      const off = mountValue({ valueType: "BOOLEAN", value: "false" });

      expect(on.text()).toBe("T:base.props.yes");
      expect(on.find(".libci-bool-chip--on").exists()).toBe(true);
      expect(off.text()).toBe("T:base.props.no");
      expect(off.find(".libci-bool-chip--off").exists()).toBe(true);
    });
  });

  describe("links and multiline", () => {
    it("http(s) URL renders as clickable link", () => {
      const w = mountValue({ valueType: "URL", value: "https://api.example.com" });

      expect(w.find("a").attributes("href")).toBe("https://api.example.com");
      expect(w.find("a").classes()).toContain("libci-copyable__text");
    });

    it("non-http URL stays plain text", () => {
      const w = mountValue({ valueType: "URL", value: "jdbc:postgresql://db:5432/app" });

      expect(w.find("a").exists()).toBe(false);
      expect(w.text()).toBe("jdbc:postgresql://db:5432/app");
    });

    it("multiline text wraps full value", () => {
      const w = mountValue({ valueType: "MULTILINE", value: "-Xmx512m\n-Xms256m" });
      const text = w.find(".libci-copyable__text");

      expect(text.text()).toBe("-Xmx512m\n-Xms256m");
      expect(text.classes()).toContain("libci-copyable__text--wrap");
      expect(w.find(".libci-system-info-value").attributes("data-type")).toBe("MULTILINE");
    });
  });

  describe("lists (LIST)", () => {
    const SHORT_LIST = "/a.jar\n/b.jar\n/c.jar";
    const LONG_LIST = Array.from({ length: 10 }, (_, i) => `/lib/dep-${i}.jar`).join("\n");

    it("lists entries line by line", () => {
      const w = mountValue({ valueType: "LIST", value: SHORT_LIST });

      expect(w.findAll("li").map(li => li.text())).toEqual(["/a.jar", "/b.jar", "/c.jar"]);
    });

    it("short list has no filter or count", () => {
      const w = mountValue({ valueType: "LIST", value: SHORT_LIST });

      expect(w.find("input").exists()).toBe(false);
      expect(w.find(".libci-system-info-value__list-count").exists()).toBe(false);
    });

    it("copy-only header floats into list, filter adds toolbar", () => {
      const short = mountValue({ valueType: "LIST", value: SHORT_LIST });
      const long = mountValue({ valueType: "LIST", value: LONG_LIST });

      expect(short.find(".libci-system-info-value__list-head--floating").exists()).toBe(true);
      expect(long.find(".libci-system-info-value__list-head--floating").exists()).toBe(false);
    });

    it("long list filters by substring, count updates", async () => {
      const w = mountValue({ valueType: "LIST", value: LONG_LIST });
      expect(w.find(".libci-system-info-value__list-count").text()).toBe("10 / 10");

      await w.find("input").setValue("dep-3");

      expect(w.findAll("li").map(li => li.text())).toEqual(["/lib/dep-3.jar"]);
      expect(w.find(".libci-system-info-value__list-count").text()).toBe("1 / 10");
    });

    it("empty list shows not-present", () => {
      expect(mountValue({ valueType: "LIST", value: "" }).text()).toBe("T:feat.systemInfo.notPresent");
    });
  });

  describe("copy", () => {
    it("copy uses visible text with converted units", async () => {
      const w = mountValue({ valueType: "BYTES", value: "2097152" });

      await copyButtonOf(w).trigger("click");

      expect(mocks.copy).toHaveBeenCalledWith("2 MB");
    });

    it("list copy gets all raw items, ignores filter", async () => {
      const w = mountValue({ valueType: "LIST", value: "/a.jar\n/b.jar" });

      await copyButtonOf(w).trigger("click");

      expect(mocks.copy).toHaveBeenCalledWith("/a.jar\n/b.jar");
    });

    it.each<[string, Partial<SystemInfoItemVO>]>([
      ["隐藏项", { valueType: "SECRET", value: null, sensitive: true }],
      ["缺失项", { value: null, present: false }],
      ["布尔项", { valueType: "BOOLEAN", value: "true" }],
    ])("%s has no copy button", (_scenario, overrides) => {
      expect(copyButtonOf(mountValue(overrides)).exists()).toBe(false);
    });
  });

  describe("hidden and absent", () => {
    it("secret shows hidden mark", () => {
      const w = mountValue({ valueType: "SECRET", value: null, sensitive: true });

      expect(w.text()).toContain("T:feat.systemInfo.hidden");
      expect(w.text()).toContain("T:feat.systemInfo.sensitive");
      expect(w.find(".libci-system-info-value__secret").exists()).toBe(true);
    });

    it("hides SECRET without sensitive flag", () => {
      const w = mountValue({ valueType: "SECRET", value: "leaked", sensitive: false });

      expect(w.text()).toContain("T:feat.systemInfo.hidden");
      expect(w.text()).not.toContain("leaked");
    });

    it("present=false shows not-present", () => {
      const w = mountValue({ value: null, present: false });

      expect(w.text()).toBe("T:feat.systemInfo.notPresent");
    });
  });
});
