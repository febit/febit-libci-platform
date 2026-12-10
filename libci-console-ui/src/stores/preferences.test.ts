/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { beforeEach, describe, expect, it, vi } from "vitest";
import { usePreferencesStore } from "@/stores/preferences";

import { setupPinia } from "@/test-utils/pinia";

const { applyLocale } = vi.hoisted(() => ({ applyLocale: vi.fn() }));
vi.mock("@/i18n", () => ({
  applyLocale,
  default: { global: { t: (key: string) => key } },
}));

describe("preferences store", () => {
  beforeEach(() => {
    setupPinia();
  });

  it("exposes the default preferences", () => {
    const store = usePreferencesStore();
    expect(store.theme).toBe("system");
    expect(store.locale).toBe("zh-CN");
    expect(store.highlightTheme).toBe("atom-one");
    expect(store.showPageHeaderDesc).toBe(true);
    expect(store.decorativeAnimations).toBe(true);
  });

  it("setTheme updates the theme", () => {
    const store = usePreferencesStore();
    store.setTheme("dark");
    expect(store.theme).toBe("dark");
  });

  it("setLocale persists the locale and applies it", () => {
    const store = usePreferencesStore();
    store.setLocale("en-US");
    expect(store.locale).toBe("en-US");
    expect(applyLocale).toHaveBeenCalledWith("en-US");
  });

  it("setHighlightTheme updates the highlight theme", () => {
    const store = usePreferencesStore();
    store.setHighlightTheme("vs");
    expect(store.highlightTheme).toBe("vs");
  });
});
