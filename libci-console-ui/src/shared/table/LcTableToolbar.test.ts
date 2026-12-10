/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { TableSource } from "@/shared/table/source";
import { mount } from "@vue/test-utils";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { h, ref } from "vue";
import LcTableToolbar from "@/shared/table/LcTableToolbar.vue";

// Only useI18n is overridden: the other exports must stay, or the shared i18n instance fails to build.
vi.mock("vue-i18n", async importOriginal => {
  const original = await importOriginal<typeof import("vue-i18n")>();
  return { ...original, useI18n: () => ({ t: (key: string) => `T:${key}` }) };
});

const mocks = vi.hoisted(() => ({ warn: vi.fn() }));

vi.mock("@/shared/utils/logger", () => ({ logger: { warn: mocks.warn } }));

interface Filters {
  status: string | null;
  keyword: string;
}

function fakeSource(initialActive = false, initialFilterActive = false) {
  const active = ref(initialActive);
  return {
    source: {
      active,
      clearFilter: vi.fn(),
      filterActive: vi.fn(() => initialFilterActive),
    } as unknown as TableSource<unknown, Filters>,
    active,
  };
}

function mountToolbar(src: TableSource<unknown, Filters>, clearable?: boolean) {
  return mount(LcTableToolbar, {
    props: { source: src, clearable },
    slots: {
      default: () => h("span", { class: "filter-slot" }, "筛选控件"),
      actions: () => h("button", { class: "action-slot" }, "新建"),
    },
  });
}

describe("shared/table/LcTableToolbar（表格工具栏）", () => {
  beforeEach(() => {
    mocks.warn.mockReset();
  });

  afterEach(() => {
    vi.restoreAllMocks();
  });

  it("渲染 filters / actions 两个分区，并分别承载对应插槽", () => {
    const { source } = fakeSource();
    const w = mountToolbar(source);

    expect(w.find(".libci-toolbar").exists()).toBe(true);
    expect(w.find(".libci-filters .filter-slot").exists()).toBe(true);
    expect(w.find(".libci-actions .action-slot").exists()).toBe(true);
  });

  it("无生效筛选 → 不渲染清除按钮", () => {
    const { source } = fakeSource(false);
    const w = mountToolbar(source);
    expect(w.findAll("button.n-button")).toHaveLength(0);
  });

  it("有生效筛选 → 渲染清除按钮（默认 clearable）", () => {
    const { source } = fakeSource(true);
    const w = mountToolbar(source);
    expect(w.text()).toContain("T:cmp.tableToolbar.action.clearFilters.label");
  });

  it("clearable=false → 即使有生效筛选也不渲染清除按钮", () => {
    const { source } = fakeSource(true);
    const w = mountToolbar(source, false);
    expect(w.findAll("button.n-button")).toHaveLength(0);
  });

  it("点击清除按钮 → 调用 source.clearFilter()", async () => {
    const { source } = fakeSource(true);
    const w = mountToolbar(source);

    await w.find("button.n-button").trigger("click");
    expect(source.clearFilter).toHaveBeenCalledTimes(1);
  });

  it("清除按钮随 active 响应式出现/消失", async () => {
    const { source, active } = fakeSource(false);
    const w = mountToolbar(source);
    expect(w.findAll("button.n-button")).toHaveLength(0);

    active.value = true;
    await w.vm.$nextTick();
    expect(w.findAll("button.n-button")).toHaveLength(1);

    active.value = false;
    await w.vm.$nextTick();
    expect(w.findAll("button.n-button")).toHaveLength(0);
  });
});
