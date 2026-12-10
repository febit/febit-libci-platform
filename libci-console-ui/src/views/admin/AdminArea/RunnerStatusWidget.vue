<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import { AdminOverviewApi } from "@/api";
import { useFetch } from "@/shared/composables/useFetch";
import { ENUMS } from "@/components/meta/enums";

const { t } = useI18n();

const fetch = useFetch(() => AdminOverviewApi.runnerMaintenance(), { immediate: true });

interface RunnerCard {
  label: string;
  value: number;
  color?: string;
}

const runnerCards = computed<RunnerCard[]>(() => {
  const data = fetch.lastData.value;
  const options = ENUMS.runnerMaintenance;
  return [
    { label: options.ENABLED.label(), value: data?.enabled ?? 0, color: options.ENABLED.color },
    { label: options.DISABLED.label(), value: data?.paused ?? 0, color: options.DISABLED.color },
    { label: options.LOCKED.label(), value: data?.locked ?? 0, color: options.LOCKED.color },
    { label: options.DEREGISTERED.label(), value: data?.deregistered ?? 0, color: options.DEREGISTERED.color },
  ];
});
</script>

<template>
  <div class="libci-panel libci-panel--flush admin-overview__card">
    <section class="libci-panel__section">
      <div class="libci-panel__section-head">
        <h3>{{ t("feat.overview.runnerMaintenance") }}</h3>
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
      <div v-else class="libci-stats-grid libci-stats-grid--compact">
        <div v-for="card in runnerCards" :key="card.label" class="libci-stat libci-stat--flush">
          <span class="libci-stat__head">
            <i :style="{ background: card.color }" class="libci-stat__bar" />
            <span class="libci-stat__label">{{ card.label }}</span>
          </span>
          <span class="libci-stat__value">{{ card.value }}</span>
        </div>
      </div>
    </section>
  </div>
</template>

<style scoped>
/* Loading / failure styles come from the global widget-state and stat classes. */

/* Compact columns: four short states, so the global grid's even split would strand the values */
.libci-stats-grid--compact {
  grid-template-columns: repeat(auto-fit, minmax(120px, 1fr));
}
</style>
