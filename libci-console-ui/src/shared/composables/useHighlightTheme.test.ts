/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { ThemeMode } from "@/shared/composables/useThemeMode";
import type { HighlightTheme } from "@/stores/preferences";
import { useHighlightTheme } from "@/shared/composables/useHighlightTheme";
import { flushPromises } from "@vue/test-utils";
import { beforeEach, describe, expect, it, vi } from "vitest";
import type { Ref } from "vue";
import { effectScope } from "vue";

const mocks = vi.hoisted(() => ({
  theme: undefined as undefined | Ref<HighlightTheme>,
  mode: undefined as undefined | Ref<ThemeMode>,
  resolveFirst: undefined as undefined | (() => void),
}));

vi.mock("@/stores/preferences", async () => {
  const { ref } = await import("vue");
  mocks.theme = ref<HighlightTheme>("atom-one");
  return { usePreferencesStore: () => ({ highlightTheme: mocks.theme }) };
});

vi.mock("./useThemeMode", async () => {
  const { ref } = await import("vue");
  mocks.mode = ref<ThemeMode>("light");
  return { useThemeMode: () => mocks.mode };
});

vi.mock("highlight.js/styles/atom-one-light.css?inline", () => ({
  default: new Promise<string>(resolve => {
    mocks.resolveFirst = () => resolve("old-css");
  }),
}));

vi.mock("highlight.js/styles/github.css?inline", () => ({ default: "github-css" }));

const STYLE_ID = "libci-hljs-theme";

describe("shared/composables/useHighlightTheme", () => {
  beforeEach(() => {
    document.getElementById(STYLE_ID)?.remove();
  });

  it("slow-loading old theme must not override the applied new theme", async () => {
    const scope = effectScope();
    scope.run(() => useHighlightTheme());

    await flushPromises();
    expect(mocks.resolveFirst).toBeTypeOf("function");
    expect(document.getElementById(STYLE_ID)).toBeNull();

    mocks.theme!.value = "github";
    await flushPromises();
    expect(document.getElementById(STYLE_ID)?.textContent).toBe("github-css");

    mocks.resolveFirst!();
    await flushPromises();
    expect(document.getElementById(STYLE_ID)?.textContent).toBe("github-css");
    scope.stop();
  });
});
