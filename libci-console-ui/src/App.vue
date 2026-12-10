<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import { darkTheme, dateEnUS, dateZhCN, lightTheme, enUS as naiveEnUS, zhCN as naiveZhCN } from "naive-ui";
import { computed, onUnmounted, watch, watchEffect } from "vue";

import { useRoute, useRouter } from "vue-router";
import { useHighlightTheme } from "@/shared/composables/useHighlightTheme";
import { loginRoute } from "@/router/loginRoute";
import DevkitFloat from "@/devkit/components/DevkitFloat.vue";
import FeedbackHost from "@/layouts/components/FeedbackHost.vue";
import LoadingBarBridge from "@/layouts/components/LoadingBarBridge.vue";
import { useAuthStore } from "@/stores/auth";
import { usePreferencesStore } from "@/stores/preferences";
import { naiveOverrides } from "@/styles/tokens";
import { applyThemeMode } from "@/shared/utils/theme";

const preferences = usePreferencesStore();
useHighlightTheme();

// useMediaQuery cleans up its listener with the scope, so the root component leaves no stale listener when HMR
// rebuilds it.
const systemDark = useMediaQuery("(prefers-color-scheme: dark)");

// System-level "reduce motion" preference: a hard fallback on top of user preferences (accessibility).
const systemReduceMotion = useMediaQuery("(prefers-reduced-motion: reduce)");
// Class lives on <html> so teleported Naive overlays and DevkitFloat inherit the reduced-motion rules too.
const reducedMotion = computed(() => !preferences.decorativeAnimations || systemReduceMotion.value);

const resolvedMode = computed<"light" | "dark">(() =>
  preferences.theme === "system" ? (systemDark.value ? "dark" : "light") : preferences.theme,
);

watchEffect(() => {
  applyThemeMode(resolvedMode.value);
});

watchEffect(() => {
  document.documentElement.classList.toggle("libci-reduced-motion", reducedMotion.value);
});
onUnmounted(() => document.documentElement.classList.remove("libci-reduced-motion"));

const overrides = computed(() => {
  void resolvedMode.value;
  return naiveOverrides();
});

const naiveTheme = computed(() => (resolvedMode.value === "dark" ? darkTheme : lightTheme));

const naiveLocale = computed(() => (preferences.locale === "en-US" ? naiveEnUS : naiveZhCN));
const naiveDateLocale = computed(() => (preferences.locale === "en-US" ? dateEnUS : dateZhCN));

const route = useRoute();
const router = useRouter();
const auth = useAuthStore();

watch(
  () => auth.isLoggedIn,
  loggedIn => {
    if (!loggedIn && route.name !== "login") {
      router.replace(loginRoute(route.fullPath));
    }
  },
);
</script>

<template>
  <NConfigProvider
    :date-locale="naiveDateLocale"
    :locale="naiveLocale"
    :theme="naiveTheme"
    :theme-overrides="overrides"
  >
    <NGlobalStyle />
    <NLoadingBarProvider>
      <LoadingBarBridge />
      <NMessageProvider :container-style="{ top: 'calc(var(--libci-topbar-h) + var(--space-md))' }" placement="top">
        <NDialogProvider>
          <NNotificationProvider>
            <FeedbackHost />

            <div class="libci-app-body">
              <router-view />
            </div>

            <DevkitFloat />
          </NNotificationProvider>
        </NDialogProvider>
      </NMessageProvider>
    </NLoadingBarProvider>
  </NConfigProvider>
</template>

<style scoped>
.libci-app-body {
  /* dvh follows the visible viewport on mobile (address bar), vh is the fallback */
  height: 100vh;
  height: 100dvh;
}
</style>

<style>
::view-transition-group(root) {
  animation: none;
}

::view-transition-old(root),
::view-transition-new(root) {
  animation: none;
  mix-blend-mode: normal;
}

/* Theme-switch wipe: both snapshots are stacked inside the view-transition pseudo tree, which is its own layering
   universe — these numbers are relative to each other, not part of the app layer ladder (--z-*). */
::view-transition-old(root) {
  z-index: 1;
}

[data-theme="light"]::view-transition-new(root) {
  z-index: 9999;
}

[data-vt-active] *,
[data-vt-active] *::before,
[data-vt-active] *::after {
  transition: none !important;
}
</style>
