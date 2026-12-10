/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { TableSource } from "@/shared/table/source";
import { TABLE_TOOLBAR_KEY } from "@/shared/table/source";
import { mount } from "@vue/test-utils";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { h, ref } from "vue";
import LcTableToolbarFilter from "@/shared/table/LcTableToolbarFilter.vue";

const mocks = vi.hoisted(() => ({ warn: vi.fn() }));

vi.mock("@/shared/utils/logger", () => ({ logger: { warn: mocks.warn } }));

function ctxOf(active: (name: string) => boolean) {
  return {
    source: {} as unknown as TableSource<unknown, Record<string, unknown>>,
    filterActive: active,
  };
}

function mountFilter(options: { active?: (name: string) => boolean; withCtx?: boolean } = {}) {
  const { active = () => false, withCtx = true } = options;
  return mount(LcTableToolbarFilter, {
    props: { name: "status" },
    slots: { default: () => h("span", { class: "inner" }, "控件") },
    global: withCtx ? { provide: { [TABLE_TOOLBAR_KEY as symbol]: ctxOf(active) } } : {},
  });
}

describe("shared/table/LcTableToolbarFilter（筛选字段容器）", () => {
  beforeEach(() => {
    mocks.warn.mockReset();
  });

  it("渲染 .libci-filter-field 并承载插槽内容", () => {
    const w = mountFilter();
    expect(w.find(".libci-filter-field").exists()).toBe(true);
    expect(w.find(".inner").text()).toBe("控件");
  });

  it("未生效 → 无 active 修饰类", () => {
    expect(mountFilter().find(".libci-filter-field").classes()).not.toContain("libci-filter-field--active");
  });

  it("该字段生效 → 加 active 描边类", () => {
    const w = mountFilter({ active: name => name === "status" });
    expect(w.find(".libci-filter-field").classes()).toContain("libci-filter-field--active");
    expect(w.find(".libci-filter-field").classes()).toContain("libci-input--changed");
  });

  // active derives per name: only the matching field lights up, not the whole row.
  it("active 按 name 派生：其他字段生效不点亮本字段", () => {
    const w = mountFilter({ active: name => name === "keyword" });
    expect(w.find(".libci-filter-field").classes()).not.toContain("libci-filter-field--active");
  });

  // active only recomputes on tracked changes: the test needs a real reactive model.
  it("生效态随上下文变化响应式更新", async () => {
    const flag = ref(false);
    const w = mountFilter({ active: () => flag.value });
    expect(w.find(".libci-filter-field").classes()).not.toContain("libci-filter-field--active");

    flag.value = true;
    await w.vm.$nextTick();
    expect(w.find(".libci-filter-field").classes()).toContain("libci-filter-field--active");
  });

  it("脱离 LcTableToolbar 使用 → 降级不描边并告警（不抛错）", () => {
    const w = mountFilter({ withCtx: false });

    expect(w.find(".libci-filter-field").exists()).toBe(true);
    expect(w.find(".libci-filter-field").classes()).not.toContain("libci-filter-field--active");
    expect(mocks.warn).toHaveBeenCalledWith("table", expect.stringContaining("status"));
  });
});
