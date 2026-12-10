<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import { NAlert } from "naive-ui";
import { useProjectScope } from "@/composables";
import { usePageTitle } from "@/shared/composables/usePageTitle";
import ActivityHeatmapWidget from "./ActivityHeatmapWidget.vue";
import HeaderWidget from "./HeaderWidget.vue";
import RecentActivitiesWidget from "./RecentActivitiesWidget.vue";
import RecentCommitsWidget from "./RecentCommitsWidget.vue";
import StatsWidget from "./StatsWidget.vue";

const { t } = useI18n();
const project = useProjectScope();

usePageTitle(() =>
  project.brief ? t("feat.projectHome.title", { name: project.brief.name ?? project.brief.fullPath }) : null,
);
</script>

<template>
  <section v-if="project.brief" class="libci-page libci-page--contained">
    <HeaderWidget />

    <NAlert v-if="project.brief?.archived" :bordered="false" type="warning">
      {{ t("feat.projectHome.archivedBanner") }}
    </NAlert>

    <StatsWidget />

    <div class="project-home__grid">
      <div class="project-home__col project-home__main">
        <RecentCommitsWidget />
      </div>

      <div class="project-home__col project-home__side">
        <ActivityHeatmapWidget />
        <RecentActivitiesWidget />
      </div>
    </div>
  </section>
</template>

<style scoped>
.project-home__grid {
  display: flex;
  gap: var(--space-md);
  flex: 1;
  min-height: 0;
}

.project-home__col {
  display: flex;
  flex-direction: column;
  gap: var(--space-md);
  min-height: 0;
}

.project-home__main {
  flex: 1;
  min-width: 0;
}

.project-home__side {
  width: 360px;
  flex-shrink: 0;
}
</style>
