/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { VNode } from "vue";
import { h } from "vue";
import type { TimeInput } from "@/shared/utils/time";
import { mount } from "@vue/test-utils";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";

type StubSlots = Record<string, (() => VNode[]) | undefined>;

// NTooltip lazy-renders its slot (hover only) and teleports to body: stub it to render synchronously.
vi.mock("naive-ui", async importOriginal => {
  const original = await importOriginal<typeof import("naive-ui")>();
  return {
    ...original,
    NTooltip: {
      name: "NTooltip",
      setup:
        (_p: unknown, { slots }: { slots: StubSlots }) =>
        () =>
          h("div", { class: "stub-tooltip" }, [
            h("span", { class: "stub-trigger" }, slots.trigger?.()),
            h("span", { class: "stub-content" }, slots.default?.()),
          ]),
    },
    NText: {
      name: "NText",
      setup:
        (p: Record<string, unknown>, { slots }: { slots: StubSlots }) =>
        () =>
          h("span", { class: p.class }, slots.default?.()),
    },
  };
});

const mounted: { unmount: () => void }[] = [];

function mountTime(props: Record<string, unknown> = {}) {
  const wrapper = mount(RelativeTime, { props, attrs: { "class": "from-attrs", "data-x": "1" } });
  mounted.push(wrapper);
  return wrapper;
}

describe("shared/components/ui/RelativeTime（相对时间）", () => {
  beforeEach(() => {
    vi.useFakeTimers();
    vi.setSystemTime(new Date("2026-03-10T12:00:00"));
  });

  afterEach(() => {
    // The scheduler is a module-level singleton: a leftover mount lets later cases see another test's subscriptions and timers.
    mounted.forEach(wrapper => wrapper.unmount());
    mounted.length = 0;
    vi.useRealTimers();
    vi.restoreAllMocks();
  });

  it("有值 → 渲染相对时间文本，不显示空占位", () => {
    const wrapper = mountTime({ value: "2026-03-10T11:55:00" as TimeInput });
    expect(wrapper.find(".libci-relative-time").text()).toBe("5 分钟前");
    expect(wrapper.find(".libci-relative-time--empty").exists()).toBe(false);
  });

  it("相对时间在整分边界推进", async () => {
    const wrapper = mountTime({ value: "2026-03-10T12:00:00" as TimeInput });
    expect(wrapper.find(".libci-relative-time").text()).toBe("刚刚");

    await vi.advanceTimersByTimeAsync(60_000);
    expect(wrapper.find(".libci-relative-time").text()).toBe("1 分钟前");

    await vi.advanceTimersByTimeAsync(60_000);
    expect(wrapper.find(".libci-relative-time").text()).toBe("2 分钟前");
  });

  it("live=false → 不注册定时器，文本冻结在挂载时刻", async () => {
    const wrapper = mountTime({ value: "2026-03-10T12:00:00" as TimeInput, live: false });
    expect(vi.getTimerCount()).toBe(0);
    expect(wrapper.find(".libci-relative-time").text()).toBe("刚刚");

    await vi.advanceTimersByTimeAsync(600_000);
    expect(wrapper.find(".libci-relative-time").text()).toBe("刚刚");
  });

  it("未到边界不刷新，定点只用一个定时器", async () => {
    const wrapper = mountTime({ value: "2026-03-10T11:59:55" as TimeInput });
    expect(wrapper.find(".libci-relative-time").text()).toBe("刚刚");

    // 12:00:55 is the target time's first minute tick.
    await vi.advanceTimersByTimeAsync(55_000);
    expect(wrapper.find(".libci-relative-time").text()).toBe("1 分钟前");

    await vi.advanceTimersByTimeAsync(4_000);
    expect(wrapper.find(".libci-relative-time").text()).toBe("1 分钟前");
    expect(vi.getTimerCount()).toBe(1);
  });

  // Emptiness is detected by the --empty modifier (the base class is always present) and the missing tooltip.
  it("空值 → 渲染破折号空态（无 tooltip 精确时间）", () => {
    for (const value of [undefined, null, "", "not-a-date"]) {
      const wrapper = mountTime({ value: value as TimeInput });
      expect(wrapper.text()).toBe("—");
      expect(wrapper.classes()).toContain("libci-relative-time--empty");
      expect(wrapper.find(".stub-tooltip").exists()).toBe(false);
    }
  });

  // NTooltip produces no DOM: inheritAttrs: false + manual v-bind must still forward external class/attrs.
  it("外部 attrs 透传到实际文本元素（含空态分支）", () => {
    const filled = mountTime({ value: "2026-03-10T11:00:00" as TimeInput });
    const text = filled.find(".libci-relative-time");
    expect(text.classes()).toContain("from-attrs");
    expect(text.attributes("data-x")).toBe("1");

    const empty = mountTime({ value: null as unknown as TimeInput });
    expect(empty.classes()).toContain("from-attrs");
    expect(empty.attributes("data-x")).toBe("1");
  });

  it("tooltip 内容携带精确时间（hover 可读绝对值）", () => {
    const wrapper = mountTime({ value: "2026-03-10T11:00:00" as TimeInput });
    expect(wrapper.find(".stub-content").text()).toBe("2026-03-10 11:00:00");
  });

  it("卸载后清理定时器（不泄漏 interval）", () => {
    expect(vi.getTimerCount()).toBe(0);
    const wrapper = mountTime({ value: "2026-03-10T12:00:00" as TimeInput });
    expect(vi.getTimerCount()).toBe(1);

    wrapper.unmount();
    expect(vi.getTimerCount()).toBe(0);
  });
});
