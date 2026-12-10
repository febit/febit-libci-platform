/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { useStorage } from "@vueuse/core";
import { defineStore } from "pinia";
import { watch } from "vue";

import type { SupportedLocale } from "@/shared/i18n";
import i18n, { applyLocale } from "@/i18n";

export type ThemePreference = "light" | "dark" | "system";
export type Locale = SupportedLocale;

export type HighlightTheme = "auto" | "a11y" | "atom-one" | "github" | "vs";

// Built per call: a module-level constant would freeze the locale that was active at import time.
export function highlightThemeOptions(): Array<{ label: string; value: HighlightTheme }> {
  return [
    { label: i18n.global.t("feat.home.preferences.option.highlightAuto"), value: "auto" },
    { label: "a11y", value: "a11y" },
    { label: "Atom One", value: "atom-one" },
    { label: "GitHub", value: "github" },
    { label: "VS", value: "vs" },
  ];
}

export const usePreferencesStore = defineStore("preferences", () => {
  const theme = useStorage<ThemePreference>("libci-ui-theme", "system");
  const locale = useStorage<Locale>("libci-ui-locale", "zh-CN");
  const highlightTheme = useStorage<HighlightTheme>("libci-ui-highlight-theme", "atom-one");
  const showPageHeaderDesc = useStorage<boolean>("libci-ui-show-page-header-desc", true);
  // When off, only decorative animations stop; functional ones (spinner, pulse, skeleton) stay.
  const decorativeAnimations = useStorage<boolean>("libci-ui-decorative-animations", true);

  function setTheme(mode: ThemePreference) {
    theme.value = mode;
  }

  watch(locale, loc => applyLocale(loc), { flush: "sync" });

  function setLocale(loc: Locale) {
    locale.value = loc;
  }

  function setHighlightTheme(value: HighlightTheme) {
    highlightTheme.value = value;
  }

  return {
    theme,
    locale,
    highlightTheme,
    showPageHeaderDesc,
    decorativeAnimations,
    setTheme,
    setLocale,
    setHighlightTheme,
  };
});
