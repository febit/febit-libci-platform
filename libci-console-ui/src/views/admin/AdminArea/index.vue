<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import { AdminOverviewApi } from "@/api";
import { useFetch } from "@/shared/composables/useFetch";
import { usePageTitle } from "@/shared/composables/usePageTitle";
import AccessOpsWidget from "./AccessOpsWidget.vue";
import DeliveryWidget from "./DeliveryWidget.vue";
import RecentPipelinesWidget from "./RecentPipelinesWidget.vue";
import ResourceScaleWidget from "./ResourceScaleWidget.vue";
import RunnerStatusWidget from "./RunnerStatusWidget.vue";

const { t } = useI18n();
usePageTitle(() => t("feat.overview.title"));

const overviewFetch = useFetch(() => AdminOverviewApi.counts(), { immediate: true });
</script>

<template>
  <section class="libci-page libci-page--flow libci-page--contained admin-overview">
    <PageHeader :desc="t('feat.overview.desc')" :title="t('feat.overview.title')" />

    <div class="admin-overview__groups">
      <ResourceScaleWidget :fetch="overviewFetch" />
      <DeliveryWidget :fetch="overviewFetch" />
      <AccessOpsWidget :fetch="overviewFetch" />
    </div>
    <RunnerStatusWidget />
    <RecentPipelinesWidget />
  </section>
</template>

<style scoped>
.admin-overview__groups {
  display: grid;
  gap: var(--space-md);
  grid-template-columns: repeat(3, minmax(0, 1fr));
}
</style>
