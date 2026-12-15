/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { DataTableColumns } from "naive-ui";
import { flushPromises, mount } from "@vue/test-utils";
import { createPinia } from "pinia";
import { describe, expect, it } from "vitest";
import i18n from "@/shared/i18n";
import { fromPromise } from "@/shared/source";
import LcTableView from "@/shared/table/LcTableView.vue";
import { useListTableSource } from "@/shared/table/source";
import { fakeAppError } from "@/test-utils/app-error";

interface Row {
  id: number;
  name: string;
}

const COLUMNS: DataTableColumns<Row> = [
  { title: "ID", key: "id" },
  { title: "Name", key: "name" },
];

const ROWS: Row[] = [
  { id: 1, name: "row-1" },
  { id: 2, name: "row-2" },
];

function mountTable(fetch: () => ReturnType<typeof fromPromise<Row[]>>, slots?: Record<string, string>) {
  return mount(LcTableView<Row, Record<string, unknown>>, {
    props: {
      source: useListTableSource<Row>({ rowKey: "id", fetch }),
      columns: COLUMNS,
    },
    slots,
    global: { plugins: [createPinia(), i18n] },
  });
}

describe("shared/table/LcTableView (loading state)", () => {
  // The loading state lives in the empty cell: an overlay would hide the header and collide with Naive's "no data".
  it("first load shows bars in empty cell, no skeleton", async () => {
    const wrapper = mountTable(() => fromPromise(new Promise<Row[]>(() => {})));
    await flushPromises();

    const glyph = wrapper.find(".libci-loading-bars svg");
    expect(glyph.exists()).toBe(true);
    expect(glyph.attributes("width")).toBe("32");
    // The label is announced only: its single text node sits inside the screen-reader span.
    expect(wrapper.find(".libci-table-view__loading .libci-sr-only").exists()).toBe(true);
    expect(wrapper.find(".libci-table-view__skeleton").exists()).toBe(false);
  });

  it("loading clears when data arrives, rows render", async () => {
    const wrapper = mountTable(() => fromPromise(Promise.resolve(ROWS)));
    await flushPromises();
    await wrapper.vm.$nextTick();

    expect(wrapper.find(".libci-loading-bars").exists()).toBe(false);
    expect(wrapper.findAll(".n-data-table-tbody .n-data-table-tr").length).toBe(ROWS.length);
  });
});

describe("shared/table/LcTableView (error state, no stale data)", () => {
  // Failure and empty are mutually exclusive states: only one of them may own the empty cell.
  it("error shows in empty cell, ignores passed empty slot", async () => {
    const boom = fakeAppError({ code: "BOOM", message: "boom" });
    const wrapper = mountTable(() => fromPromise(Promise.reject(boom)), {
      empty: "<span>暂无自定义记录</span>",
    });
    await flushPromises();

    const state = wrapper.find(".libci-table-view__error-state");
    expect(state.exists()).toBe(true);
    expect(state.text()).toContain("加载失败");
    expect(state.text()).toContain("boom");
    expect(wrapper.find(".libci-table-view__empty").exists()).toBe(false);
    expect(wrapper.text()).not.toContain("暂无自定义记录");
    expect(wrapper.find(".libci-table-view__overlay").exists()).toBe(false);
  });
});
