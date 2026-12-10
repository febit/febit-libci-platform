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

vi.mock("vue-i18n", () => ({ useI18n: () => ({ t: mocks.t }) }));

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

describe("shared/table/LcCursorPager（游标翻页条）", () => {
  beforeEach(() => {
    mocks.t.mockClear();
  });

  it("三个按钮按 prev / refresh / next 顺序渲染", () => {
    const { wrapper } = mountPager();
    expect(buttons(wrapper).order).toEqual([
      "T:cmp.tableView.action.prev.label:",
      "T:cmp.tableView.action.refresh.label:",
      "T:cmp.tableView.action.next.label:",
    ]);
  });

  it("无边界时 prev / next 均禁用", () => {
    const { wrapper } = mountPager({ hasPrev: false, hasNext: false });
    const { prev, next, refresh } = buttons(wrapper);

    expect(isDisabled(prev)).toBe(true);
    expect(isDisabled(next)).toBe(true);
    expect(isDisabled(refresh)).toBe(false);
  });

  it("边界可用时 prev / next 解禁", () => {
    const { wrapper } = mountPager({ hasPrev: true, hasNext: true });
    const { prev, next } = buttons(wrapper);

    expect(isDisabled(prev)).toBe(false);
    expect(isDisabled(next)).toBe(false);
  });

  it("busy 时全部按钮禁用（含 refresh，防连点）", () => {
    const { wrapper } = mountPager({ busy: true, hasPrev: true, hasNext: true });
    const { prev, refresh, next } = buttons(wrapper);

    expect(isDisabled(prev)).toBe(true);
    expect(isDisabled(refresh)).toBe(true);
    expect(isDisabled(next)).toBe(true);
  });

  it("busy 时 refresh 换成加载 glyph，空闲时回到刷新图标", () => {
    const idle = mountPager({ hasPrev: true, hasNext: true }).wrapper;
    expect(buttons(idle).refresh.find(".libci-loading-dots-fade").exists()).toBe(false);
    expect(buttons(idle).refresh.attributes("aria-busy")).toBeUndefined();

    const busy = mountPager({ busy: true, hasPrev: true, hasNext: true }).wrapper;
    expect(buttons(busy).refresh.find(".libci-loading-dots-fade").exists()).toBe(true);
    expect(buttons(busy).refresh.attributes("aria-busy")).toBe("true");
  });

  it("点击分别触发 prev / refresh / next", async () => {
    const { pager, wrapper } = mountPager({ hasPrev: true, hasNext: true });
    const { prev, refresh, next } = buttons(wrapper);

    await prev.trigger("click");
    await refresh.trigger("click");
    await next.trigger("click");

    expect(pager.prev).toHaveBeenCalledTimes(1);
    expect(pager.refresh).toHaveBeenCalledTimes(1);
    expect(pager.next).toHaveBeenCalledTimes(1);
  });

  it("已加载计数渲染到后缀文案", () => {
    const { wrapper } = mountPager({ loadedCount: 42 });
    expect(wrapper.find(".libci-table-view__pager-suffix").text()).toBe("T:cmp.tableView.cursorLoaded:42");
  });

  // Reading props.pager directly would stop state changes from driving the disabled buttons.
  it("pager 状态变化响应式驱动按钮禁用", async () => {
    const { pager, wrapper } = mountPager({ hasNext: false });
    expect(isDisabled(buttons(wrapper).next)).toBe(true);

    pager.hasNext = true;
    await wrapper.vm.$nextTick();
    expect(isDisabled(buttons(wrapper).next)).toBe(false);

    pager.busy = true;
    await wrapper.vm.$nextTick();
    expect(isDisabled(buttons(wrapper).next)).toBe(true);
  });

  it("loadedCount 缺省时按 0 渲染（不出现 undefined）", () => {
    const { wrapper } = mountPager({ loadedCount: undefined });
    expect(wrapper.find(".libci-table-view__pager-suffix").text()).toBe("T:cmp.tableView.cursorLoaded:0");
  });
});
