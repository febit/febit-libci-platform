<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { RunnerScope } from "@/api/schema";
import { computed, ref, watch } from "vue";
import { GitReposApi } from "@/api";
import { usePageTitle } from "@/shared/composables/usePageTitle";
import { useProjectStore } from "@/stores/project";

const projectStore = useProjectStore();
const { t } = useI18n();
usePageTitle(() => (projectStore.fullPath ? `${t("feat.nav.runners")} - ${projectStore.fullPath}` : null));

const level = ref<RunnerScope>("PROJECT");
const repoId = ref<string | null>(null);
const repoArchived = ref(false);
watch(repoId, (id, _oldId, onCleanup) => {
  let stale = false;
  onCleanup(() => {
    stale = true;
  });
  repoArchived.value = false;
  if (!id) {
    return;
  }
  void GitReposApi.find({ repoId: id })
    .then(fresh => {
      if (!stale) {
        repoArchived.value = fresh.archived === true;
      }
    })
    .catch(() => {
      if (!stale) {
        repoArchived.value = false;
      }
    });
});
const readonly = computed(() =>
  level.value === "GIT_REPO"
    ? projectStore.brief?.archived === true || repoArchived.value
    : level.value === "PROJECT" && projectStore.brief?.archived === true,
);

const levels = computed<Array<{ value: RunnerScope; label: string }>>(() => [
  { value: "PROJECT", label: t("base.props.project") },
  { value: "SYSTEM", label: t("base.props.system") },
  { value: "GIT_REPO", label: t("base.props.gitRepo") },
]);
</script>

<template>
  <section v-if="projectStore.projectId" class="libci-page project-runners">
    <PageHeader :desc="t('feat.projectRunners.desc')" :title="t('feat.nav.runners')" />

    <div class="libci-panel libci-panel--table">
      <div class="libci-toolbar">
        <GitRepoScopeSwitcher v-model="level" v-model:repo-id="repoId" :options="levels" repo-level="GIT_REPO" />
      </div>

      <template v-if="level === 'PROJECT'">
        <RunnerTable :project-id="projectStore.projectId as number" :readonly="readonly" scope="PROJECT" />
      </template>
      <template v-else-if="level === 'GIT_REPO'">
        <!-- Keyed by repo: runner rows are loaded per repo and would otherwise keep the previous one. -->
        <RunnerTable v-if="repoId" :key="repoId" :readonly="readonly" :repo-id="repoId" scope="GIT_REPO" />
        <div v-else class="libci-pick-overlay">
          <GitRepoPickCard
            v-model="repoId"
            :hint="t('cmp.state.pickGitRepoHint')"
            :title="t('cmp.state.compositePick')"
          />
        </div>
      </template>
      <template v-else>
        <RunnerTable scope="SYSTEM" />
      </template>
    </div>
  </section>
</template>
