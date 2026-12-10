<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { ProjectActivityDaily } from "@/api/schema";
import dayjs from "dayjs";
import { ProjectActivitiesApi } from "@/api";
import { useProjectScopedFetch } from "@/composables";
import { formatDate } from "@/shared/utils/time";

defineOptions({ name: "ProjectHomeActivityHeatmap" });

// Contract: must match naive-ui's HeatmapDataItem shape.
interface HeatmapItem {
  timestamp: number;
  value?: number | null;
}

const { t } = useI18n();

const ACTIVITY_DAYS = 150;

const heatFetch = useProjectScopedFetch<ProjectActivityDaily[]>(
  projectId => ProjectActivitiesApi.dailyCounts({ projectId, days: ACTIVITY_DAYS }),
  { errorsToCaller: true },
);

const heatmapData = computed<HeatmapItem[]>(() =>
  (heatFetch.lastData.value ?? []).map(d => ({ timestamp: dayjs(d.date).valueOf(), value: d.count })),
);

const loadingData = computed<HeatmapItem[]>(() =>
  Array.from({ length: ACTIVITY_DAYS }, (_, i) => ({
    timestamp: dayjs()
      .subtract(ACTIVITY_DAYS - 1 - i, "day")
      .valueOf(),
    value: null,
  })),
);

const hasActivity = computed(() => heatmapData.value.some(d => (d.value ?? 0) > 0));

function tooltipLabel(props: HeatmapItem): string {
  const count = props.value ?? 0;
  return `${formatDate(props.timestamp)} · ${count} ${t("feat.projectHome.activityCount")}`;
}
</script>

<template>
  <section class="libci-panel project-home__heatmap">
    <div class="libci-panel__header">
      <h3>{{ t("feat.projectHome.activityHeatmap") }}</h3>
      <span class="project-home__heatmap__window">{{ t("feat.projectHome.activityWindow") }}</span>
    </div>

    <WidgetState
      v-if="heatFetch.error.value && !heatFetch.lastData.value"
      :error="heatFetch.error.value"
      :retry="heatFetch.retry"
      center
      kind="error"
    />
    <WidgetState
      v-else-if="heatFetch.lastData.value && !hasActivity"
      :message="t('feat.projectActivities.empty.none')"
      kind="empty"
    />
    <NHeatmap
      v-else
      :data="heatmapData"
      :loading="heatFetch.loading.value && !heatFetch.lastData.value"
      :loading-data="loadingData"
      :tooltip="true"
      :x-gap="4"
      :y-gap="4"
      size="small"
    >
      <template #tooltip="{ timestamp, value }">
        {{ tooltipLabel({ timestamp, value }) }}
      </template>
    </NHeatmap>
  </section>
</template>

<style scoped>
.project-home__heatmap {
  flex: none;
  height: auto;
}

.project-home__heatmap :deep(.n-heatmap) {
  max-width: 100%;
}

.project-home__heatmap__window {
  font-size: var(--text-sm);
  color: var(--libci-color-text-tertiary);
}
</style>
