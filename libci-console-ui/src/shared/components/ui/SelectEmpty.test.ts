/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { mount } from "@vue/test-utils";
import { describe, expect, it, vi } from "vitest";
import SelectEmpty from "@/shared/components/ui/SelectEmpty.vue";

vi.mock("vue-i18n", async importOriginal => ({
  ...(await importOriginal<typeof import("vue-i18n")>()),
  useI18n: () => ({ t: (key: string) => `T:${key}` }),
}));

describe("shared/components/ui/SelectEmpty", () => {
  it("loading -> glyph only, text for screen readers", () => {
    const w = mount(SelectEmpty, { props: { loading: true } });

    expect(w.find(".libci-loading-bars svg").exists()).toBe(true);
    expect(w.find(".libci-sr-only").text()).toBe("T:cmp.state.loading");
  });

  it("empty state shows text, overridable by caller", () => {
    expect(mount(SelectEmpty).text()).toBe("T:cmp.selects.empty");
    expect(mount(SelectEmpty, { props: { message: "输入关键字搜索" } }).text()).toBe("输入关键字搜索");
  });
});
