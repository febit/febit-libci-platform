/*
 * Copyright 2026-present febit.org (support@febit.org)
 * SPDX-License-Identifier: Apache-2.0
 */
// Real-browser guard: max-height leaves LcTableView's flex:1 without a definite main size, so the
// table body collapses to 0 and even the empty state disappears.
import type { VueWrapper } from "@vue/test-utils";
import { flushPromises, mount } from "@vue/test-utils";
import { createPinia } from "pinia";
import { afterEach, describe, expect, it, vi } from "vitest";
import i18n from "@/shared/i18n";
import { fromPromise } from "@/shared/source";
import RecentPipelinesWidget from "@/views/admin/AdminArea/RecentPipelinesWidget.vue";
import "@/styles/tokens.css";
import "@/styles/global.css";

const mocks = vi.hoisted(() => ({
  holdoutPipelines: vi.fn(),
}));

vi.mock("@/api", () => ({
  AdminOverviewApi: { holdoutPipelines: mocks.holdoutPipelines },
}));

const mounted: VueWrapper[] = [];

async function settle(): Promise<void> {
  await flushPromises();
  for (let i = 0; i < 2; i++) {
    await new Promise<void>(resolve => requestAnimationFrame(() => resolve()));
  }
}

afterEach(() => {
  for (const wrapper of mounted.splice(0)) {
    wrapper.unmount();
  }
});

describe("overview retained-pipelines table (real browser)", () => {
  it("table has definite height, empty state visible", async () => {
    mocks.holdoutPipelines.mockReturnValue(fromPromise(Promise.resolve([])));
    const wrapper = mount(RecentPipelinesWidget, {
      attachTo: document.body,
      global: { plugins: [createPinia(), i18n] },
    });
    mounted.push(wrapper);
    await settle();

    const view = wrapper.get(".libci-table-view").element as HTMLElement;
    const table = wrapper.get(".n-data-table").element as HTMLElement;
    expect(view.clientHeight).toBeGreaterThan(200);
    expect(table.clientHeight).toBeGreaterThan(100);
    expect(wrapper.get(".n-data-table-empty").text()).toContain("noPipeline");
  });
});
