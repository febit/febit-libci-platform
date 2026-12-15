/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { flushPromises, mount } from "@vue/test-utils";
import { NDialogProvider, NMessageProvider, NNotificationProvider } from "naive-ui";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { defineComponent, h, nextTick } from "vue";
import { createI18n } from "vue-i18n";

import FeedbackHost from "@/layouts/components/FeedbackHost.vue";
import { useNotifyStore } from "@/stores/notify";
import { setupPinia } from "@/test-utils/pinia";

let wrapper: ReturnType<typeof mount> | undefined;

function mountHost() {
  const i18n = createI18n({ legacy: false, locale: "en", messages: { en: {} } });
  wrapper = mount(
    defineComponent({
      setup() {
        return () =>
          h(NMessageProvider, null, {
            default: () =>
              h(NNotificationProvider, null, {
                default: () =>
                  h(NDialogProvider, null, {
                    default: () => h(FeedbackHost),
                  }),
              }),
          });
      },
    }),
    { global: { plugins: [i18n] } },
  );
}

/** The action label is our own contract; naive's notification/button classes are not. */
function retryButtons(): HTMLButtonElement[] {
  return Array.from(document.body.querySelectorAll<HTMLButtonElement>("button")).filter(button =>
    button.textContent?.includes("Retry"),
  );
}

describe("feedbackHost", () => {
  beforeEach(() => setupPinia());
  afterEach(() => {
    wrapper?.unmount();
    wrapper = undefined;
    document.body.innerHTML = "";
  });

  it("toast with action -> renders button, runs action and closes", async () => {
    mountHost();
    const store = useNotifyStore();
    const run = vi.fn();
    store.push({ kind: "error", message: "boom", ttl: 0, action: { label: "Retry", run } });

    await flushPromises();
    await nextTick();

    const buttons = retryButtons();
    expect(buttons).toHaveLength(1);

    await buttons[0]!.click();
    await nextTick();

    expect(run).toHaveBeenCalledTimes(1);
    expect(useNotifyStore().notifications.length).toBe(0);
  });

  it("toast without action -> no button", async () => {
    mountHost();
    useNotifyStore().push({ kind: "error", message: "boom", ttl: 0 });

    await flushPromises();
    await nextTick();

    expect(retryButtons()).toHaveLength(0);
    expect(useNotifyStore().notifications.length).toBe(1);
  });
});
