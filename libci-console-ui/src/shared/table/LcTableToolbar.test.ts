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

describe("shared/table/LcTableToolbar (table toolbar)", () => {
  beforeEach(() => {
    mocks.warn.mockReset();
  });

  afterEach(() => {
    vi.restoreAllMocks();
  });

  it("renders filters / actions sections with slots", () => {
    const { source } = fakeSource();
    const w = mountToolbar(source);

    expect(w.find(".libci-toolbar").exists()).toBe(true);
    expect(w.find(".libci-filters .filter-slot").exists()).toBe(true);
    expect(w.find(".libci-actions .action-slot").exists()).toBe(true);
  });

  it("no active filter -> no clear button", () => {
    const { source } = fakeSource(false);
    const w = mountToolbar(source);
    expect(w.findAll("button.n-button")).toHaveLength(0);
  });

  it("active filter -> clear button (default clearable)", () => {
    const { source } = fakeSource(true);
    const w = mountToolbar(source);
    expect(w.text()).toContain("T:cmp.tableToolbar.action.clearFilters.label");
  });

  it("clearable=false -> no clear button even with filter", () => {
    const { source } = fakeSource(true);
    const w = mountToolbar(source, false);
    expect(w.findAll("button.n-button")).toHaveLength(0);
  });

  it("clear button calls source.clearFilter()", async () => {
    const { source } = fakeSource(true);
    const w = mountToolbar(source);

    await w.find("button.n-button").trigger("click");
    expect(source.clearFilter).toHaveBeenCalledTimes(1);
  });

  it("clear button appears/disappears with active", async () => {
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
