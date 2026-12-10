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
import IconLucideGitBranch from "~icons/lucide/git-branch";
import IconLucideServer from "~icons/lucide/server";
import IconLucideVariable from "~icons/lucide/variable";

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
      key: "gitInstances",
      label: t("feat.overview.counts.gitInstances"),
      value: c?.gitInstances ?? 0,
      icon: IconLucideGitBranch,
      route: "admin-git-instances",
    },
    {
      key: "runners",
      label: t("feat.overview.counts.runners"),
      value: c?.runners ?? 0,
      icon: IconLucideServer,
      route: "admin-runners",
    },
    {
      key: "systemCiVariables",
      label: t("feat.overview.counts.systemCiVariables"),
      value: c?.systemCiVariables ?? 0,
      icon: IconLucideVariable,
      route: "admin-system-variables",
    },
  ];
});
</script>

<template>
  <div class="libci-panel libci-panel--flush admin-overview__card">
    <section class="libci-panel__section">
      <div class="libci-panel__section-head">
        <h3>{{ t("feat.overview.groups.accessOps") }}</h3>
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
