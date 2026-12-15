/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { DOMWrapper, VueWrapper } from "@vue/test-utils";
import { mount } from "@vue/test-utils";
import type { Pager } from "@/shared/table/pager";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { reactive } from "vue";
import LcCursorPager from "@/shared/table/LcCursorPager.vue";

const mocks = vi.hoisted(() => ({
  t: vi.fn((key: string, named?: Record<string, unknown>) => `T:${key}:${named?.total ?? ""}`),
}));

vi.mock("vue-i18n", async importOriginal => ({
  ...(await importOriginal<typeof import("vue-i18n")>()),
  useI18n: () => ({ t: mocks.t }),
}));

interface PagerShape {
  busy: boolean;
  hasPrev: boolean;
  hasNext: boolean;
  loadedCount?: number;
}

type Mock = ReturnType<typeof vi.fn>;
type FakePager = PagerShape & {
  prev: Mock;
  next: Mock;
  refresh: Mock;
  goto: Mock;
  resolve: Mock;
};

// State fields must be top-level and reactive: raw mutations bypass the proxy and update nothing.
function fakePager(partial: Partial<PagerShape> = {}): FakePager {
  return reactive({
    busy: false,
    hasPrev: false,
    hasNext: false,
    loadedCount: 0,
    ...partial,
    prev: vi.fn(),
    next: vi.fn(),
    refresh: vi.fn(),
    goto: vi.fn(),
    resolve: vi.fn(),
  }) as FakePager;
}

function mountPager(partial: Partial<PagerShape> = {}) {
  const pager = fakePager(partial);
  const asPager = pager as unknown as Pager<unknown, unknown>;
  return { pager, wrapper: mount(LcCursorPager, { props: { pager: asPager } }) };
}

const isDisabled = (b: DOMWrapper<Element>): boolean => (b.element as HTMLButtonElement).disabled;

function buttons(wrapper: VueWrapper) {
  const all = wrapper.findAll("button.n-button");
  const byTitle = (key: string) => all.find(b => b.attributes("title") === `T:${key}:`)!;
  return {
    order: all.map(b => b.attributes("title")),
    prev: byTitle("cmp.tableView.action.prev.label"),
    refresh: byTitle("cmp.tableView.action.refresh.label"),
    next: byTitle("cmp.tableView.action.next.label"),
  };
}

describe("shared/table/LcCursorPager (cursor pager)", () => {
  beforeEach(() => {
    mocks.t.mockClear();
  });

  it("renders prev / refresh / next in order", () => {
    const { wrapper } = mountPager();
    expect(buttons(wrapper).order).toEqual([
      "T:cmp.tableView.action.prev.label:",
      "T:cmp.tableView.action.refresh.label:",
      "T:cmp.tableView.action.next.label:",
    ]);
  });

  it("prev / next disabled when no edges", () => {
    const { wrapper } = mountPager({ hasPrev: false, hasNext: false });
    const { prev, next, refresh } = buttons(wrapper);

    expect(isDisabled(prev)).toBe(true);
    expect(isDisabled(next)).toBe(true);
    expect(isDisabled(refresh)).toBe(false);
  });

  it("enables prev / next when edges available", () => {
    const { wrapper } = mountPager({ hasPrev: true, hasNext: true });
    const { prev, next } = buttons(wrapper);

    expect(isDisabled(prev)).toBe(false);
    expect(isDisabled(next)).toBe(false);
  });

  it("busy disables all buttons", () => {
    const { wrapper } = mountPager({ busy: true, hasPrev: true, hasNext: true });
    const { prev, refresh, next } = buttons(wrapper);

    expect(isDisabled(prev)).toBe(true);
    expect(isDisabled(refresh)).toBe(true);
    expect(isDisabled(next)).toBe(true);
  });

  it("busy swaps refresh for loading glyph", () => {
    const idle = mountPager({ hasPrev: true, hasNext: true }).wrapper;
    expect(buttons(idle).refresh.find(".libci-loading-dots-fade").exists()).toBe(false);
    expect(buttons(idle).refresh.attributes("aria-busy")).toBeUndefined();

    const busy = mountPager({ busy: true, hasPrev: true, hasNext: true }).wrapper;
    expect(buttons(busy).refresh.find(".libci-loading-dots-fade").exists()).toBe(true);
    expect(buttons(busy).refresh.attributes("aria-busy")).toBe("true");
  });

  it("clicking triggers prev / refresh / next", async () => {
    const { pager, wrapper } = mountPager({ hasPrev: true, hasNext: true });
    const { prev, refresh, next } = buttons(wrapper);

    await prev.trigger("click");
    await refresh.trigger("click");
    await next.trigger("click");

    expect(pager.prev).toHaveBeenCalledTimes(1);
    expect(pager.refresh).toHaveBeenCalledTimes(1);
    expect(pager.next).toHaveBeenCalledTimes(1);
  });

  it("renders loaded count in suffix", () => {
    const { wrapper } = mountPager({ loadedCount: 42 });
    expect(wrapper.find(".libci-table-view__pager-suffix").text()).toBe("T:cmp.tableView.cursorLoaded:42");
  });

  // Reading props.pager directly would stop state changes from driving the disabled buttons.
  it("pager state changes update disabled buttons", async () => {
    const { pager, wrapper } = mountPager({ hasNext: false });
    expect(isDisabled(buttons(wrapper).next)).toBe(true);

    pager.hasNext = true;
    await wrapper.vm.$nextTick();
    expect(isDisabled(buttons(wrapper).next)).toBe(false);

    pager.busy = true;
    await wrapper.vm.$nextTick();
    expect(isDisabled(buttons(wrapper).next)).toBe(true);
  });

  it("renders 0 when loadedCount missing", () => {
    const { wrapper } = mountPager({ loadedCount: undefined });
    expect(wrapper.find(".libci-table-view__pager-suffix").text()).toBe("T:cmp.tableView.cursorLoaded:0");
  });
});
