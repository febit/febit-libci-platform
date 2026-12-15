<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { GitRepoBrief, PipelineVO } from "@/api/schema";
import type { AccessDecision } from "@/domain/permission";
import { higherPermissionDecision } from "@/domain/permission";
import { NAlert, NTab, NTabs, NTooltip } from "naive-ui";
import { computed, defineAsyncComponent, ref, watch } from "vue";
import { useRoute, useRouter } from "vue-router";
import IconLucideActivity from "~icons/lucide/activity";
import IconLucideArrowLeft from "~icons/lucide/arrow-left";
import IconLucideExternalLink from "~icons/lucide/external-link";
import IconLucideFolderGit2 from "~icons/lucide/folder-git-2";
import IconLucidePlay from "~icons/lucide/play";
import IconLucideServer from "~icons/lucide/server";
import IconLucideSettings2 from "~icons/lucide/settings-2";
import IconLucideSlidersHorizontal from "~icons/lucide/sliders-horizontal";
import IconLucideVariable from "~icons/lucide/variable";
import IconLucideWebhook from "~icons/lucide/webhook";
import IconMdiStar from "~icons/mdi/star";
import IconMdiStarOutline from "~icons/mdi/star-outline";
import { GitReposApi } from "@/api";
import { useGitRepoStar, useProjectNav, useProjectScope } from "@/composables";
import { useFeedback } from "@/shared/composables/useFeedback";
import { useFetch } from "@/shared/composables/useFetch";
import { usePageTitle } from "@/shared/composables/usePageTitle";
import { formatDate } from "@/shared/utils/time";
import { gitInstanceKindMeta } from "@/components/meta/enums";
import { pipelineTriggeredNotice } from "@/components/meta/pipeline";
import { projectGitRepoPath, projectSectionPath } from "@/router/projectRoutes";
import { ProjScope } from "@/domain/project-scopes";
import PipelineTriggerDrawer from "@/views/project/components/PipelineTriggerDrawer.vue";
import Chip from "@/shared/components/ui/Chip.vue";
import CiSettingsTab from "./CiSettingsTab.vue";
import OverviewTab from "./OverviewTab.vue";
import SettingsTab from "./SettingsTab.vue";
import WebhooksTab from "./WebhooksTab.vue";

// Must stay async: a static import would merge it into the RepoHome chunk (INEFFECTIVE_DYNAMIC_IMPORT).
const Pipelines = defineAsyncComponent(() => import("@/views/project/Pipelines.vue"));

const route = useRoute();
const router = useRouter();
const project = useProjectScope();
const { t } = useI18n();

const repoId = computed(() => String(route.params.gitRepoId ?? ""));

const fetch = useFetch(() => GitReposApi.find({ repoId: repoId.value }), { immediate: true, errorsToCaller: true });
// Must be a deep ref, not fetch.lastData: lastData is a shallowRef and would not track the star toggle's optimistic write.
const repo = ref<GitRepoBrief | null>(null);
watch(
  () => fetch.lastData.value,
  data => {
    repo.value = data ?? null;
  },
  { immediate: true },
);
// First load only: counting a stale-data reload would remount the header, tab bar and active tab.
const repoLoading = computed(() => fetch.lastData.value === undefined && fetch.loading.value);
const repoError = computed(() => fetch.error.value);
usePageTitle(() => (repo.value ? t("feat.projectGitRepoHome.title", { name: repo.value.name }) : null));

type TabKey = "overview" | "pipelines" | "runners" | "ciSettings" | "variables" | "webhooks" | "settings";
const activeTab = ref<TabKey>("overview");
const TAB_DEFS = computed<{ key: TabKey; label: string; icon: Component }[]>(() => [
  { key: "overview", label: t("feat.nav.overview"), icon: IconLucideActivity },
  { key: "pipelines", label: t("feat.nav.pipelines"), icon: IconLucidePlay },
  { key: "runners", label: t("feat.nav.runners"), icon: IconLucideServer },
  { key: "ciSettings", label: t("feat.nav.ciSettings"), icon: IconLucideSlidersHorizontal },
  { key: "variables", label: t("feat.nav.variables"), icon: IconLucideVariable },
  { key: "webhooks", label: t("feat.nav.integrations"), icon: IconLucideWebhook },
  { key: "settings", label: t("feat.nav.settings"), icon: IconLucideSettings2 },
]);

// The tab must live in the query (?tab=): the layout keys off route.path and would remount on a path param.
function tabFromQuery(): TabKey | "" {
  const raw = route.query.tab;
  const key = Array.isArray(raw) ? raw[0] : raw;
  return typeof key === "string" && TAB_DEFS.value.some(t => t.key === key) ? (key as TabKey) : "";
}

const initialTab = tabFromQuery();
if (initialTab) {
  activeTab.value = initialTab;
}
watch(activeTab, key => {
  const fullPath = project.brief?.fullPath;
  if (fullPath && String(route.query.tab ?? "") !== key) {
    router
      .replace({ path: projectGitRepoPath(fullPath, repoId.value), query: { ...route.query, tab: key } })
      .catch(() => {});
  }
});
watch(
  () => route.query.tab,
  () => {
    const key = tabFromQuery() || "overview";
    if (key !== activeTab.value) {
      activeTab.value = key;
    }
  },
);

const canTrigger = computed<AccessDecision>(() =>
  higherPermissionDecision(project.can(ProjScope.GitRepoTriggerPipeline), t("base.action.higherPermission.tooltip")),
);
const isArchived = computed(() => repo.value?.archived === true);
const archivedBanner = computed(() => {
  const date = repo.value?.archivedAt ? formatDate(repo.value.archivedAt) : "";
  return date
    ? t("feat.projectGitRepoHome.archivedBanner", { date })
    : t("feat.projectGitRepoHome.archivedBannerNoDate");
});
const triggerDecision = computed<AccessDecision>(() =>
  isArchived.value ? t("feat.projectGitRepoHome.archivedReadonly") : canTrigger.value,
);

const { toggle: toggleRepoStar } = useGitRepoStar();

function toggleStar(): Promise<void> {
  return repo.value ? toggleRepoStar(repo.value) : Promise.resolve();
}

const showTrigger = ref(false);
const feedback = useFeedback();
const { goPipeline } = useProjectNav();

function onPipelineTriggered(pipeline: PipelineVO): void {
  feedback.notify(pipelineTriggeredNotice(pipeline, goPipeline));
}

const repoName = computed(() => repo.value?.name ?? "");
const homeUrl = computed(() => repo.value?.homeUrl ?? "");

// noopener/noreferrer are mandatory: the new tab must not get a handle on this page (tabnabbing).
function openHomeUrl(): void {
  if (homeUrl.value) {
    window.open(homeUrl.value, "_blank", "noopener,noreferrer");
  }
}

const brandItem = computed(() => gitInstanceKindMeta(repo.value?.instance?.kind));
const brandIcon = computed(() => brandItem.value.icon as Component);
const brandColor = computed(() => brandItem.value.iconColor);

function goBack() {
  const fullPath = project.brief?.fullPath;
  if (fullPath) {
    void router.push(projectSectionPath(fullPath, "git-repos"));
  }
}

function onTabChange(v: string | number) {
  activeTab.value = v as TabKey;
}
</script>

<template>
  <section v-if="repoLoading" class="libci-page repo-home repo-home__state">
    <WidgetState kind="loading" />
  </section>

  <section v-else-if="repoError" class="libci-page repo-home repo-home__state">
    <WidgetState :error="repoError" :retry="fetch.retry" kind="error" />
  </section>

  <section v-else-if="repo" class="libci-page repo-home">
    <PageHeader :icon="IconLucideFolderGit2" :title="repo.name ?? repo.path">
      <template #subtitle>
        <div class="repo-home__subtitle">
          <NTooltip trigger="hover">
            <template #trigger>
              <component :is="brandIcon" :color="brandColor" :size="16" class="repo-home__brand" />
            </template>
            {{ repo.instance?.name ?? repo.instanceId }}
          </NTooltip>
          <Chip v-if="isArchived" :round="false" bordered size="tiny" tone="warning">
            {{ t("base.status.archived") }}
          </Chip>
        </div>
      </template>
      <template #extra>
        <ActionButton
          :icon="IconLucideArrowLeft"
          :tooltip="t('feat.projectGitRepoHome.back')"
          size="small"
          tone="neutral"
          @click="goBack"
        />
        <ActionButton
          v-if="homeUrl"
          :icon="IconLucideExternalLink"
          :tooltip="t('feat.projectGitRepoHome.actions.openHome')"
          size="small"
          tone="neutral"
          @click="openHomeUrl"
        />
        <ActionButton
          :access-decision="() => triggerDecision"
          :icon="IconLucidePlay"
          :tooltip="t('feat.projectGitRepoHome.actions.trigger')"
          size="small"
          tone="teal"
          @click="showTrigger = true"
        >
          {{ t("feat.projectGitRepoHome.actions.trigger") }}
        </ActionButton>
        <ActionButton
          :action="toggleStar"
          :icon="repo.starred ? IconMdiStar : IconMdiStarOutline"
          :tone="repo.starred ? 'gold' : 'neutral'"
          :tooltip="
            repo.starred ? t('feat.projectGitRepoHome.actions.unstar') : t('feat.projectGitRepoHome.actions.star')
          "
          size="small"
        />
      </template>
    </PageHeader>

    <NAlert v-if="isArchived" :bordered="false" class="repo-home__archived-banner" type="warning">
      {{ archivedBanner }}
    </NAlert>

    <NTabs :value="activeTab" class="repo-home__tabs" type="line" @update:value="onTabChange">
      <NTab v-for="tab in TAB_DEFS" :key="tab.key" :name="tab.key">
        <span class="repo-home__tab-label">
          <component :is="tab.icon" v-if="tab.icon" :size="15" />
          {{ tab.label }}
        </span>
      </NTab>
    </NTabs>

    <div class="repo-home__body">
      <OverviewTab v-if="activeTab === 'overview'" :repo="repo" />

      <Pipelines v-else-if="activeTab === 'pipelines'" :git-repo-id="repoId" :readonly="isArchived" mode="embedded" />

      <div v-else-if="activeTab === 'runners'" class="libci-panel repo-home__panel">
        <RunnerTable :readonly="isArchived" :repo-id="repoId" scope="GIT_REPO" />
      </div>

      <CiSettingsTab v-else-if="activeTab === 'ciSettings'" :readonly="isArchived" :repo-id="repoId" />

      <div v-else-if="activeTab === 'variables'" class="libci-panel repo-home__panel">
        <CiVariableTable :readonly="isArchived" :repo-id="repoId" scope="GIT_REPO" />
      </div>

      <WebhooksTab v-else-if="activeTab === 'webhooks'" :repo="repo" :repo-id="repoId" :repo-name="repoName" />

      <SettingsTab v-else-if="activeTab === 'settings'" :repo-id="repoId" @updated="fetch.retry" />
    </div>

    <PipelineTriggerDrawer
      v-model:show="showTrigger"
      :access-code="ProjScope.GitRepoTriggerPipeline"
      :git-repo-id="repoId"
      @saved="onPipelineTriggered"
    />
  </section>
</template>

<style scoped>
.repo-home {
  display: flex;
  flex-direction: column;
  gap: var(--space-md);
}

.repo-home__state {
  align-items: center;
  justify-content: center;
  min-height: 240px;
}

.repo-home__subtitle {
  display: inline-flex;
  align-items: center;
  gap: var(--space-sm);
}

.repo-home__archived-banner {
  flex: 0 0 auto;
}

.repo-home__brand {
  flex-shrink: 0;
  cursor: default;
}

.repo-home__tabs {
  margin-top: calc(var(--space-sm) * -1);
}

.repo-home__tab-label {
  display: inline-flex;
  align-items: center;
  gap: var(--space-6);
}

/* A definite height is required here, or nested flex:1 pages and tables collapse. */
.repo-home__body {
  flex: 1 1 auto;
  min-height: 0;
  display: flex;
  flex-direction: column;
}

/* The card must never be the scroll container: inner content scrolls on its own under a sticky toolbar. */
.repo-home__panel {
  flex: 1 1 auto;
  min-height: 0;
}

.repo-home__body > .libci-page {
  flex: 1 1 auto;
  min-height: 0;
}
</style>
