<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { Component } from "vue";
import type { RouteRecordName } from "vue-router";
import { RouterLink } from "vue-router";
import type { AdminOverviewCountsVO } from "@/api/schema";
import type { FetchHandle } from "@/shared/composables/useFetch";
import IconLucideListChecks from "~icons/lucide/list-checks";
import IconLucideWaypoints from "~icons/lucide/waypoints";
import IconLucideWorkflow from "~icons/lucide/workflow";

const { t } = useI18n();
const { fetch } = defineProps<{ fetch: FetchHandle<AdminOverviewCountsVO> }>();

interface ResourceCard {
  key: keyof AdminOverviewCountsVO;
  label: string;
  value: number;
  icon: Component;
  route: RouteRecordName;
}

const cards = computed<ResourceCard[]>(() => {
  const c = fetch.lastData.value;
  return [
    {
      key: "pipelines",
      label: t("feat.overview.counts.pipelines"),
      value: c?.pipelines ?? 0,
      icon: IconLucideWorkflow,
      route: "admin-pipelines",
    },
    {
      key: "jobs",
      label: t("feat.overview.counts.jobs"),
      value: c?.jobs ?? 0,
      icon: IconLucideListChecks,
      route: "admin-jobs",
    },
    {
      key: "holdoutPipelines",
      label: t("feat.overview.counts.holdoutPipelines"),
      value: c?.holdoutPipelines ?? 0,
      icon: IconLucideWaypoints,
      route: "admin-holdouts",
    },
  ];
});
</script>

<template>
  <div class="libci-panel libci-panel--flush admin-overview__card">
    <section class="libci-panel__section">
      <div class="libci-panel__section-head">
        <h3>{{ t("feat.overview.groups.delivery") }}</h3>
      </div>
      <WidgetState
        v-if="fetch.loading.value && !fetch.lastData.value"
        :message="t('cmp.state.loading')"
        kind="loading"
      />
      <WidgetState
        v-else-if="fetch.error.value && !fetch.lastData.value"
        :error="fetch.error.value ?? null"
        :retry="fetch.retry"
        kind="error"
      />
      <div v-else class="libci-stats-grid">
        <RouterLink
          v-for="card in cards"
          :key="card.key"
          :to="{ name: card.route }"
          class="libci-stat libci-stat--flush is-link"
        >
          <span class="libci-stat__head">
            <span class="libci-stat__icon"><component :is="card.icon" /></span>
            <span class="libci-stat__label">{{ card.label }}</span>
          </span>
          <span class="libci-stat__value">{{ card.value }}</span>
        </RouterLink>
      </div>
    </section>
  </div>
</template>
