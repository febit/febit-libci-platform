<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { PipelineStatsVO, PipelineStatus } from "@/api/schema";
import { ProjectPipelinesApi } from "@/api";
import { useProjectNav, useProjectScopedFetch } from "@/composables";
import { ENUMS } from "@/components/meta/enums";
import { useFetchView } from "@/shared/composables/useFetch";

defineOptions({ name: "ProjectHomeStats" });

const { t } = useI18n();
const { pathOf } = useProjectNav();

const statsFetch = useProjectScopedFetch<PipelineStatsVO>(projectId => ProjectPipelinesApi.stats({ projectId }), {
  errorsToCaller: true,
});

const { loading, failed } = useFetchView(statsFetch);

interface StatCard {
  key: keyof PipelineStatsVO;
  label: string;
  value: number;
  color: string;
  status?: PipelineStatus;
}

const statCards = computed<StatCard[]>(() => {
  const stats = statsFetch.lastData.value;
  return [
    { key: "all", label: t("cmp.stat.all"), value: stats?.all ?? 0, color: "var(--libci-color-text-secondary)" },
    {
      key: "running",
      label: t("cmp.stat.running"),
      value: stats?.running ?? 0,
      color: ENUMS.pipelineStatus.running.color,
      status: "running",
    },
    {
      key: "success",
      label: t("cmp.stat.success"),
      value: stats?.success ?? 0,
      color: ENUMS.pipelineStatus.success.color,
      status: "success",
    },
    {
      key: "failed",
      label: t("cmp.stat.failed"),
      value: stats?.failed ?? 0,
      color: ENUMS.pipelineStatus.failed.color,
      status: "failed",
    },
    {
      key: "canceled",
      label: t("cmp.stat.canceled"),
      value: stats?.canceled ?? 0,
      color: ENUMS.pipelineStatus.canceled.color,
      status: "canceled",
    },
  ];
});
</script>

<template>
  <WidgetState v-if="failed" :error="statsFetch.error.value" :retry="statsFetch.retry" center kind="error" />
  <div v-else class="libci-stats-grid">
    <!-- Must stay links, not buttons: right-click / new window work and the numbers stay selectable. -->
    <RouterLink
      v-for="s in statCards"
      :key="s.key"
      :to="pathOf('pipelines')"
      class="libci-stat libci-stat--interactive"
    >
      <span class="libci-stat__head">
        <EnumDot v-if="s.status" :options="ENUMS.pipelineStatus" :value="s.status" />
        <i v-else :style="{ background: s.color }" class="libci-stat__bar" />
        <span class="libci-stat__label">{{ s.label }}</span>
      </span>
      <span v-if="loading" class="libci-skeleton libci-stat__value--skeleton" />
      <span v-else class="libci-stat__value">{{ s.value }}</span>
    </RouterLink>
  </div>
</template>
