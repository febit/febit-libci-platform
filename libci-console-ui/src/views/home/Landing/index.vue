<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import { NLayout, NLayoutSider } from "naive-ui";
import { useI18n } from "vue-i18n";

import { usePageTitle } from "@/shared/composables/usePageTitle";
import FeedWidget from "./FeedWidget.vue";
import HeroWidget from "./HeroWidget.vue";
import PinnedWidget from "./PinnedWidget.vue";
import ProjectsWidget from "./ProjectsWidget.vue";

const { t } = useI18n();

usePageTitle(() => t("feat.nav.landing"));
</script>

<template>
  <div class="libci-page libci-page--flow libci-page--contained libci-landing">
    <NLayout class="libci-landing__layout" has-sider>
      <NLayoutSider :content-style="{ overflow: 'visible' }" :width="320" content-class="libci-landing__left">
        <HeroWidget />
        <FeedWidget />
      </NLayoutSider>

      <NLayout content-class="libci-landing__main">
        <div class="libci-landing__right">
          <PinnedWidget />
          <ProjectsWidget />
        </div>
      </NLayout>
    </NLayout>
  </div>
</template>

<style scoped>
.libci-landing {
  width: 100%;
}

.libci-landing__layout,
:deep(.n-layout),
:deep(.n-layout-sider) {
  background: transparent;
}

/* The page scrolls as one; the layout grows with both columns instead of pinning each to the viewport. */
.libci-landing__layout {
  flex: 0 0 auto;
  height: auto;
  min-height: 0;
  overflow: visible;
}

.libci-landing__layout :deep(.n-layout-sider) {
  height: auto;
}

/* Naive writes overflow:auto inline on the sider scroll container; content-style overrides it without !important. */
.libci-landing__layout :deep(.libci-landing__left) {
  display: flex;
  flex: 0 0 auto;
  flex-direction: column;
  gap: var(--space-md);
  height: auto;
  padding: var(--space-sm) 0 var(--space-sm) var(--space-sm);
}

.libci-landing__layout :deep(.libci-landing__main) {
  height: auto;
  overflow: visible;
  padding: var(--space-sm);
}

.libci-landing__right {
  display: flex;
  flex-direction: column;
  gap: var(--space-md);
}

/* Cards must never flex: the global .libci-panel height:100% would flatten the identity card first and clip it. */
.libci-landing__layout :deep(.libci-landing__left) > *,
.libci-landing__right > * {
  flex: 0 0 auto;
  height: auto;
}
</style>
