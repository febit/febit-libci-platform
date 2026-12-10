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
import IconLucideFolderGit2 from "~icons/lucide/folder-git-2";
import IconLucideGitCommit from "~icons/lucide/git-commit";
import IconLucideLayers from "~icons/lucide/layers";
import IconLucideUsers from "~icons/lucide/users";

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
      key: "projectSpaces",
      label: t("feat.overview.counts.projectSpaces"),
      value: c?.projectSpaces ?? 0,
      icon: IconLucideLayers,
      route: "admin-space",
    },
    {
      key: "projects",
      label: t("feat.overview.counts.projects"),
      value: c?.projects ?? 0,
      icon: IconLucideFolderGit2,
      route: "admin-projects",
    },
    {
      key: "gitRepos",
      label: t("feat.overview.counts.gitRepos"),
      value: c?.gitRepos ?? 0,
      icon: IconLucideGitCommit,
      route: "admin-git-repos",
    },
    {
      key: "accounts",
      label: t("feat.overview.counts.accounts"),
      value: c?.accounts ?? 0,
      icon: IconLucideUsers,
      route: "admin-accounts",
    },
  ];
});
</script>

<template>
  <div class="libci-panel libci-panel--flush admin-overview__card">
    <section class="libci-panel__section">
      <div class="libci-panel__section-head">
        <h3>{{ t("feat.overview.groups.resourceScale") }}</h3>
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
