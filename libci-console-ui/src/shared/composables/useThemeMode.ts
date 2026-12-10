/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { onUnmounted, readonly, ref } from "vue";

import type { ThemeMode } from "@/shared/utils/theme";
import { readThemeMode } from "@/shared/utils/theme";

export type { ThemeMode } from "@/shared/utils/theme";

// One observer for the whole app: a MutationObserver per consumer (one per enum cell in a table) is pure overhead.
const sharedMode = ref<ThemeMode>(readThemeMode());
let observer: MutationObserver | null = null;
let subscribers = 0;

function ensureObserver(): void {
  if (observer != null || !window.MutationObserver) {
    return;
  }
  observer = new MutationObserver(() => {
    const next = readThemeMode();
    if (next !== sharedMode.value) {
      sharedMode.value = next;
    }
  });
  observer.observe(document.documentElement, { attributes: true, attributeFilter: ["data-theme"] });
}

export function useThemeMode(): Readonly<Ref<ThemeMode>> {
  // New consumers may start after a previous batch unsubscribed: resync before handing out the ref.
  sharedMode.value = readThemeMode();
  ensureObserver();
  subscribers++;
  onUnmounted(() => {
    subscribers--;
    if (subscribers === 0) {
      observer?.disconnect();
      observer = null;
    }
  });
  return readonly(sharedMode);
}
