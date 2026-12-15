/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
// Real-browser guard: a missing hint must not let the footer actions fall back to space-between and scatter the buttons.
import type { VueWrapper } from "@vue/test-utils";
import { mount } from "@vue/test-utils";
import { NButton } from "naive-ui";
import { h, nextTick } from "vue";
import { afterEach, describe, expect, it } from "vitest";
import i18n from "@/shared/i18n";
import LcFormDrawer from "@/shared/form/LcFormDrawer.vue";
import "@/styles/tokens.css";
import "@/styles/global.css";

const mounted: VueWrapper[] = [];

async function settle(): Promise<void> {
  await nextTick();
  await new Promise<void>(resolve => requestAnimationFrame(() => requestAnimationFrame(() => resolve())));
}

async function mountFooter(hint?: string): Promise<void> {
  const wrapper = mount(LcFormDrawer, {
    props: { show: true, title: "probe", hint },
    slots: {
      footer: () => [h(NButton, null, () => "Secondary"), h(NButton, { type: "primary" }, () => "Primary")],
    },
    global: { plugins: [i18n] },
  });
  mounted.push(wrapper);
  await settle();
}

function footerParts(): { row: HTMLElement; actions: HTMLElement; buttons: HTMLElement[] } {
  const row = document.querySelector<HTMLElement>(".libci-drawer-footer-row")!;
  const actions = row.querySelector<HTMLElement>(".libci-drawer-footer-actions")!;
  return { row, actions, buttons: [...actions.querySelectorAll<HTMLElement>("button")] };
}

afterEach(() => {
  for (const wrapper of mounted.splice(0)) {
    wrapper.unmount();
  }
});

describe("drawer footer actions (real browser)", () => {
  it.each([undefined, "已选 2 项"])("hint=%s keeps buttons right-aligned", async hint => {
    await mountFooter(hint);
    const { row, actions, buttons } = footerParts();

    expect(buttons).toHaveLength(2);
    expect(actions.getBoundingClientRect().right).toBeCloseTo(row.getBoundingClientRect().right, 0);
    expect(buttons[1]!.getBoundingClientRect().left - buttons[0]!.getBoundingClientRect().right).toBeLessThan(20);
  });
});
