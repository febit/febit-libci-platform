/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { Pager } from "@/shared/table/pager";
import { mount } from "@vue/test-utils";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { reactive } from "vue";
import LcCursorLoadMore from "@/shared/table/LcCursorLoadMore.vue";

const mocks = vi.hoisted(() => ({
  t: vi.fn((key: string, named?: Record<string, unknown>) => `T:${key}:${named?.total ?? ""}`),
}));

vi.mock("vue-i18n", () => ({ useI18n: () => ({ t: mocks.t }) }));

interface PagerShape {
  busy: boolean;
  hasNext: boolean;
  loadedCount: number;
}

type FakePager = PagerShape & { loadMore: ReturnType<typeof vi.fn> };

// State fields must be top-level and reactive: raw mutations bypass the proxy and update nothing.
function fakePager(partial: Partial<PagerShape> = {}): FakePager {
  return reactive({
    busy: false,
    hasNext: false,
    loadedCount: 0,
    ...partial,
    loadMore: vi.fn(),
  }) as FakePager;
}

function mountFooter(partial: Partial<PagerShape> = {}) {
  const pager = fakePager(partial);
  const wrapper = mount(LcCursorLoadMore, {
    props: { pager: pager as unknown as Pager<unknown, unknown> },
  });
  return { pager, wrapper };
}

function mountInTable(pager: FakePager) {
  const Host = {
    components: { LcCursorLoadMore },
    setup: () => ({ pager }),
    template: `
      <div class="libci-table-view">
        <div class="n-data-table-base-table-body"></div>
        <LcCursorLoadMore :pager="pager" />
      </div>`,
  };
  return mount(Host);
}

describe("shared/table/LcCursorLoadMore（内联滚动加载状态）", () => {
  beforeEach(() => {
    mocks.t.mockClear();
  });

  it("累计为 0 且无更多时整体隐藏（v-show）", () => {
    const { wrapper } = mountFooter({ loadedCount: 0, hasNext: false });
    expect((wrapper.find(".libci-table-view__pager").element as HTMLElement).style.display).toBe("none");
  });

  it("累计为 0 但还有更多时显示状态行，避免「有可加载却无提示」", () => {
    const { wrapper } = mountFooter({ loadedCount: 0, hasNext: true });
    const root = wrapper.find(".libci-table-view__pager");
    expect((root.element as HTMLElement).style.display).not.toBe("none");
    expect(root.classes()).toContain("libci-table-view__pager--inline");
  });

  it("有数据且可加载：只显示已加载计数，不渲染固定按钮或下拉提示", () => {
    const { wrapper } = mountFooter({ loadedCount: 42, hasNext: true });
    const root = wrapper.find(".libci-table-view__pager");
    expect(root.isVisible()).toBe(true);
    expect(root.find("button").exists()).toBe(false);
    expect(root.text()).toContain("T:cmp.tableView.cursorLoaded:42");
    expect(root.text()).not.toContain("cursorScrollHint");
    expect(root.text()).not.toContain("cmp.state.loading");
  });

  it("busy 时显示加载 glyph 与「加载中」文案", () => {
    const { wrapper } = mountFooter({ loadedCount: 42, hasNext: true, busy: true });
    expect(wrapper.find(".libci-loading-dots-fade").exists()).toBe(true);
    expect(wrapper.text()).toContain("T:cmp.state.loading");
  });

  it("到底（无更多）显示已加载全部且按钮不存在", () => {
    const { wrapper } = mountFooter({ loadedCount: 42, hasNext: false });
    expect(wrapper.find(".libci-table-view__pager button").exists()).toBe(false);
    expect(wrapper.find(".libci-table-view__pager-suffix").text()).toBe("T:cmp.tableView.cursorEnd:42");
    expect(wrapper.find(".libci-table-view__pager").classes()).toContain("libci-table-view__pager--end");
  });

  it("挂载不触发 loadMore；用户滚动到底才触发（受控加载）", async () => {
    const pager = fakePager({ loadedCount: 42, hasNext: true });
    const wrapper = mountInTable(pager);
    await wrapper.vm.$nextTick();

    expect(pager.loadMore).not.toHaveBeenCalled();
    await wrapper.find(".n-data-table-base-table-body").trigger("scroll");
    expect(pager.loadMore).toHaveBeenCalledTimes(1);
  });

  it("busy 或无更多时滚动不重复触发", async () => {
    const busyPager = fakePager({ loadedCount: 42, hasNext: true, busy: true });
    const busyWrapper = mountInTable(busyPager);
    await busyWrapper.vm.$nextTick();
    await busyWrapper.find(".n-data-table-base-table-body").trigger("scroll");
    expect(busyPager.loadMore).not.toHaveBeenCalled();

    const endPager = fakePager({ loadedCount: 42, hasNext: false });
    const endWrapper = mountInTable(endPager);
    await endWrapper.vm.$nextTick();
    await endWrapper.find(".n-data-table-base-table-body").trigger("scroll");
    expect(endPager.loadMore).not.toHaveBeenCalled();
  });

  it("pager 状态变化响应式驱动后缀", async () => {
    const { pager, wrapper } = mountFooter({ loadedCount: 42, hasNext: true });
    expect(wrapper.find(".libci-table-view__pager-suffix").text()).toContain("cursorLoaded");

    pager.hasNext = false;
    await wrapper.vm.$nextTick();
    expect(wrapper.find(".libci-table-view__pager-suffix").text()).toBe("T:cmp.tableView.cursorEnd:42");
  });
});
