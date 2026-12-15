/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
// Real-browser guard: a confirm opened while the drawer is still sliding in must follow the trigger, not the stale entrance rect.
import type { VueWrapper } from "@vue/test-utils";
import { mount } from "@vue/test-utils";
import { h, nextTick } from "vue";
import { afterEach, expect, it } from "vitest";
import ActionButton from "@/components/ui/ActionButton.vue";
import LcFormDrawer from "@/shared/form/LcFormDrawer.vue";
import i18n from "@/shared/i18n";
import "@/styles/tokens.css";
import "@/styles/global.css";

const mounted: VueWrapper[] = [];

afterEach(() => {
  for (const wrapper of mounted.splice(0)) {
    wrapper.unmount();
  }
});

it("confirm opened during drawer entrance follows trigger", async () => {
  const wrapper = mount(LcFormDrawer, {
    props: { show: true, title: "probe" },
    slots: {
      footer: () =>
        h(ActionButton, {
          label: "启用快捷关联",
          confirm: true,
          confirmTitle: "确认启用快捷关联？",
          action: async () => true,
          accessDecision: () => true,
        }),
    },
    global: { plugins: [i18n] },
  });
  mounted.push(wrapper);
  await nextTick();
  const trigger = document.querySelector<HTMLButtonElement>(".libci-action-btn")!;
  trigger.click();
  await new Promise<void>(resolve => setTimeout(resolve, 500));
  await nextTick();
  const follower = document.querySelector<HTMLElement>(".v-binder-follower-content")!;
  expect(follower).toBeTruthy();
  expect(Math.abs(follower.getBoundingClientRect().x - trigger.getBoundingClientRect().x)).toBeLessThan(300);
});
