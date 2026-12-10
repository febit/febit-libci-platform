/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { HighlightTheme } from "@/stores/preferences";
import { usePreferencesStore } from "@/stores/preferences";
import { storeToRefs } from "pinia";
import { watch } from "vue";
import { useThemeMode } from "./useThemeMode";

type ThemeLoader = () => Promise<string>;

const THEME_LOADERS: Record<HighlightTheme, { dark: ThemeLoader; light: ThemeLoader }> = {
  "auto": {
    light: () => import("highlight.js/styles/atom-one-light.css?inline").then(m => m.default),
    dark: () => import("highlight.js/styles/atom-one-dark.css?inline").then(m => m.default),
  },
  "a11y": {
    light: () => import("highlight.js/styles/a11y-light.css?inline").then(m => m.default),
    dark: () => import("highlight.js/styles/a11y-dark.css?inline").then(m => m.default),
  },
  "atom-one": {
    light: () => import("highlight.js/styles/atom-one-light.css?inline").then(m => m.default),
    dark: () => import("highlight.js/styles/atom-one-dark.css?inline").then(m => m.default),
  },
  "github": {
    light: () => import("highlight.js/styles/github.css?inline").then(m => m.default),
    dark: () => import("highlight.js/styles/github-dark.css?inline").then(m => m.default),
  },
  "vs": {
    light: () => import("highlight.js/styles/vs.css?inline").then(m => m.default),
    dark: () => import("highlight.js/styles/vs2015.css?inline").then(m => m.default),
  },
};

const CSS_CACHE = new Map<ThemeLoader, string>();

async function loadCss(loader: ThemeLoader): Promise<string> {
  const cached = CSS_CACHE.get(loader);
  if (cached) {
    return cached;
  }
  const css = await loader();
  CSS_CACHE.set(loader, css);
  return css;
}

const STYLE_ID = "libci-hljs-theme";

function installStyle(css: string): void {
  let el = document.getElementById(STYLE_ID) as HTMLStyleElement | null;
  if (!el) {
    el = document.createElement("style");
    el.id = STYLE_ID;
    document.head.appendChild(el);
  }
  el.textContent = css;
}

export function useHighlightTheme(): void {
  const preferences = usePreferencesStore();
  const mode = useThemeMode();
  const { highlightTheme } = storeToRefs(preferences);

  let seq = 0;
  watch(
    [highlightTheme, mode],
    async () => {
      const current = ++seq;
      const css = await loadCss(THEME_LOADERS[highlightTheme.value][mode.value]);
      if (current === seq) {
        installStyle(css);
      }
    },
    { immediate: true },
  );
}
