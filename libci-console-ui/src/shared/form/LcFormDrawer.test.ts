/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
// Reopening while the previous load is still running must not let the two loads interleave.
import { flushPromises, mount } from "@vue/test-utils";
import { describe, expect, it, vi } from "vitest";
import { defineComponent, inject } from "vue";
import i18n from "@/shared/i18n";
import { LC_FORM_HIGHLIGHT_CHANGED_KEY } from "@/shared/form/useFormModel";
import LcFormDrawer from "./LcFormDrawer.vue";

describe("shared/form/LcFormDrawer（加载串行化）", () => {
  it("连续打开不会并发加载，后一次在前一次完成后执行", async () => {
    let active = 0;
    let peak = 0;
    const load = vi.fn(async () => {
      active++;
      peak = Math.max(peak, active);
      await new Promise(resolve => setTimeout(resolve, 10));
      active--;
    });

    const wrapper = mount(LcFormDrawer, {
      global: { plugins: [i18n] },
      props: { show: false, title: "probe", load },
    });

    await wrapper.setProps({ show: true });
    await wrapper.setProps({ show: false });
    await wrapper.setProps({ show: true });
    await new Promise(resolve => setTimeout(resolve, 60));

    expect(load).toHaveBeenCalledTimes(2);
    expect(peak).toBe(1);
  });

  it("被后续打开取代的加载能感知失效", async () => {
    const seen: boolean[] = [];
    const finish: Array<() => void> = [];
    const load = vi.fn(
      (ctx?: { isStale: () => boolean }) =>
        new Promise<void>(resolve => {
          finish.push(() => {
            seen.push(ctx?.isStale() ?? false);
            resolve();
          });
        }),
    );

    const wrapper = mount(LcFormDrawer, {
      global: { plugins: [i18n] },
      props: { show: false, title: "probe", load },
    });

    await wrapper.setProps({ show: true });
    await wrapper.setProps({ show: false });
    await wrapper.setProps({ show: true });
    await Promise.resolve();

    // The first load (entity A) finishes after entity B was opened: callers must see it as stale.
    finish[0]?.();
    await flushPromises();
    finish[1]?.();
    await flushPromises();

    expect(seen).toEqual([true, false]);
  });
});

describe("shared/form/LcFormDrawer（抽屉内变更高亮）", () => {
  const Probe = defineComponent({
    setup() {
      return () => (inject(LC_FORM_HIGHLIGHT_CHANGED_KEY, false) ? "on" : "off");
    },
  });

  it("向 slot 子树提供高亮开关", () => {
    const wrapper = mount(LcFormDrawer, {
      global: { plugins: [i18n] },
      props: { show: true, title: "probe" },
      slots: { default: Probe },
    });
    expect(wrapper.findComponent(Probe).text()).toBe("on");
  });
});
