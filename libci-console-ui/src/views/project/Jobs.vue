<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { JobVO } from "@/api/schema";
import type { PullToLoadExposed } from "@/shared/components/ui/PullToLoad.vue";
import { computed, onMounted, ref, watch } from "vue";
import IconLucideFolderGit2 from "~icons/lucide/folder-git-2";
import IconLucideRefreshCw from "~icons/lucide/refresh-cw";
import IconLucideWaypoints from "~icons/lucide/waypoints";
import { GitReposApi, ProjectJobsApi } from "@/api";
import { useRealtimePipelines } from "@/composables";
import { usePageTitle } from "@/shared/composables/usePageTitle";
import { cursorRange, mergeJobRows } from "@/domain/pipeline";
import { useProjectStore } from "@/stores/project";

const projectStore = useProjectStore();
const projectId = computed(() => projectStore.projectId ?? 0);
const { t } = useI18n();
usePageTitle(() => (projectStore.fullPath ? `${t("base.props.job")} - ${projectStore.fullPath}` : null));

const gitRepoIds = ref<string[]>([]);
const pipelineId = ref<number | null>(null);

const PAGE_SIZE = 25;

let largestId: number | undefined;
let smallestId: number | undefined;

function filterBody() {
  return {
    projectId: projectId.value,
    gitRepoIds: gitRepoIds.value.length ? gitRepoIds.value.map(Number) : undefined,
    pipelineId: pipelineId.value ?? undefined,
  };
}

async function fetchPage(cursor: { beforeId?: number; afterId?: number }) {
  return await ProjectJobsApi.list({
    projectId: projectId.value,
    limit: PAGE_SIZE,
    body: { ...filterBody(), ...cursor },
  });
}

const scroll = ref<PullToLoadExposed<JobVO>>();
const rows = computed(() => scroll.value?.rows ?? []);

// Cursors come from ids, not row positions: the endpoint does not guarantee an order.
watch(
  rows,
  list => {
    const range = cursorRange(list, row => row.id);
    largestId = range.largest;
    smallestId = range.smallest;
  },
  { immediate: true },
);

// Contract: the caller extracts the pipeline id from its own row set.
const { snapshotOf } = useRealtimePipelines(
  computed(() => rows.value.map(r => r.pipelineId).filter((id): id is number => id != null)),
);

const liveRows = computed<JobVO[]>(() => mergeJobRows(rows.value, snapshotOf));

async function fetchInitial(): Promise<JobVO[]> {
  if (!projectId.value) {
    return [];
  }
  return await fetchPage({});
}

async function fetchNewer(): Promise<JobVO[]> {
  if (!projectId.value || largestId == null) {
    return [];
  }
  return await fetchPage({ afterId: largestId });
}

async function fetchOlder(): Promise<JobVO[]> {
  if (!projectId.value || smallestId == null) {
    return [];
  }
  return await fetchPage({ beforeId: smallestId });
}

function refresh(): Promise<void> {
  return scroll.value?.refresh() ?? Promise.resolve();
}

onMounted(() => void scroll.value?.refresh());
watch([projectId, gitRepoIds, pipelineId], () => void scroll.value?.refresh());

const isLoading = computed(() => (scroll.value?.loading ?? false) && (scroll.value?.rows.length ?? 0) === 0);
const isEmpty = computed(
  () => !!scroll.value && !(scroll.value.loading ?? false) && (scroll.value.rows?.length ?? 0) === 0,
);

const selectedJobId = ref<number | null>(null);
const selectedJob = computed<JobVO | null>(() => {
  if (selectedJobId.value == null) {
    return null;
  }
  return liveRows.value.find(j => j.id === selectedJobId.value) ?? null;
});
// JobVO carries a GitRepoLiteVO without `archived`; fetch the selected job's repo before gating job actions.
const selectedJobRepoArchived = ref(false);
watch(
  () => selectedJob.value?.gitRepo?.id,
  (id, _oldId, onCleanup) => {
    let stale = false;
    onCleanup(() => {
      stale = true;
    });
    selectedJobRepoArchived.value = false;
    if (id == null) {
      return;
    }
    void GitReposApi.find({ repoId: String(id) })
      .then(fresh => {
        if (!stale) {
          selectedJobRepoArchived.value = fresh.archived === true;
        }
      })
      .catch(() => {
        if (!stale) {
          selectedJobRepoArchived.value = false;
        }
      });
  },
  { immediate: true },
);

watch(rows, list => {
  // The selection can disappear (filter, scope switch): keeping it leaves the panel blank, since the auto-select below
  // only runs for a null selection. Only judge on a non-empty list, or a mid-refresh empty snapshot drops it.
  if (list.length > 0 && selectedJobId.value != null && !liveRows.value.some(j => j.id === selectedJobId.value)) {
    selectedJobId.value = null;
  }
  if (list.length > 0 && selectedJobId.value == null) {
    const first = liveRows.value[0];
    if (first) {
      selectedJobId.value = first.id ?? null;
    }
  }
});

function selectJob(job: JobVO) {
  selectedJobId.value = job.id ?? null;
}
</script>

<template>
  <section class="libci-page">
    <PageHeader :title="t('base.props.job')" />

    <div class="libci-panel">
      <div class="libci-jobs__split">
        <div class="libci-jobs__list">
          <div class="libci-jobs__controls">
            <GitRepoPopselect v-model="gitRepoIds" multiple>
              <template #default="{ label }">
                <FilterButton
                  :active="gitRepoIds.length > 0"
                  :icon="IconLucideFolderGit2"
                  :label="label || t('entity.job.filters.gitRepo.placeholder')"
                  :max-width="96"
                />
              </template>
            </GitRepoPopselect>
            <PipelinePopselect v-model="pipelineId">
              <template #default="{ label }">
                <FilterButton :active="pipelineId != null" :icon="IconLucideWaypoints" :label="label" :max-width="96" />
              </template>
            </PipelinePopselect>
            <span class="libci-jobs__controls-spacer" />
            <ActionButton
              :action="refresh"
              :icon="IconLucideRefreshCw"
              :tooltip="t('base.action.refresh.tooltip')"
              size="small"
              tone="sky"
            />
          </div>

          <div class="libci-viewport">
            <PullToLoad
              ref="scroll"
              :content-padding="'var(--space-sm) var(--space-md) var(--space-sm)'"
              :fetch-initial="fetchInitial"
              :fetch-newer="fetchNewer"
              :fetch-older="fetchOlder"
              :has-more-by="list => list.length === PAGE_SIZE"
              :immediate="false"
              :items="liveRows"
              :key-of="row => row.id ?? 0"
              :row-gap="4"
            >
              <template #default="{ row }">
                <JobCard
                  :active="selectedJob ? selectedJob.id === row.id : undefined"
                  :job="row"
                  @select="selectJob(row)"
                />
              </template>
            </PullToLoad>

            <div v-if="isLoading" class="libci-jobs__overlay libci-viewport-state">
              <WidgetState center kind="loading" />
            </div>
            <div v-else-if="scroll?.error" class="libci-jobs__overlay libci-viewport-state">
              <WidgetState :error="scroll.error" :retry="refresh" center kind="error" />
            </div>
            <div v-else-if="isEmpty" class="libci-jobs__overlay libci-viewport-state">
              <WidgetState
                :message="
                  t(gitRepoIds.length || pipelineId != null ? 'entity.job.empty.noMatch' : 'entity.job.empty.none')
                "
                center
                kind="empty"
              />
            </div>
          </div>
        </div>

        <div class="libci-jobs__detail">
          <template v-if="isLoading">
            <div class="libci-jobs__detail-head" />
            <div class="libci-jobs__detail-body">
              <div class="libci-skeleton libci-skel--h6" style="margin-bottom: var(--space-sm); width: 60%" />
              <div class="libci-skeleton libci-skel--step" />
              <div class="libci-skeleton libci-skel--step" style="width: 70%" />
              <div class="libci-skeleton libci-skel--step" />
              <div class="libci-skeleton libci-skel--step" style="width: 60%" />
              <div class="libci-skeleton libci-skel--divider" />
              <div v-for="n in 4" :key="n" class="libci-skeleton libci-skel--card" />
            </div>
          </template>
          <template v-else-if="selectedJob">
            <JobPanel
              :job="selectedJob"
              :readonly="projectStore.brief?.archived || selectedJobRepoArchived"
              @changed="refresh"
            />
          </template>
          <div v-else class="libci-jobs__detail-empty">
            {{ t("cmp.state.selJob") }}
          </div>
        </div>
      </div>
    </div>
  </section>
</template>

<style scoped>
.libci-jobs__split {
  display: flex;
  flex: 1;
  min-height: 0;
  overflow: auto hidden;
}

.libci-jobs__list {
  width: 420px;
  flex-shrink: 0;
  display: flex;
  flex-direction: column;
  min-height: 0;
  overflow: hidden;
  border-right: 1px solid var(--libci-color-border);
}

.libci-jobs__controls {
  display: flex;
  align-items: center;
  gap: var(--space-sm);
  padding: 0 var(--space-md);
  height: var(--libci-bar-h);
  border-bottom: 1px solid var(--libci-color-border);
  flex-shrink: 0;
}

.libci-jobs__controls-spacer {
  flex: 1;
  min-width: var(--space-sm);
}

.libci-jobs__overlay {
  position: absolute;
  inset: 0;
  z-index: 2;
  background: transparent;
}

.libci-skel--h6 {
  height: 18px;
  margin-bottom: var(--space-sm);
}

.libci-skel--step {
  height: 20px;
  margin-bottom: var(--space-sm);
  border-radius: var(--radius-sm);
}

.libci-skel--step:nth-child(2n) {
  width: 68%;
}

.libci-skel--divider {
  height: 1px;
  margin: var(--space-sm) 0 var(--space-sm);
  background: var(--libci-color-border);
  animation: none;
}

.libci-skel--card {
  height: 42px;
  margin-bottom: var(--space-xs);
  border-radius: var(--radius-md);
}

.libci-job-card {
  margin-bottom: var(--space-xs);
  background: transparent;
}

.libci-jobs__detail {
  flex: 1;
  min-width: 480px;
  display: flex;
  flex-direction: column;
}

.libci-jobs__detail-head {
  display: flex;
  align-items: center;
  padding: 0 var(--space-md) 0 var(--space-md);
  height: var(--libci-bar-h);
  border-bottom: 1px solid var(--libci-color-border);
  flex-shrink: 0;
}

.libci-jobs__detail-body {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
}

.libci-jobs__detail-empty {
  display: flex;
  align-items: center;
  justify-content: center;
  height: 100%;
  color: var(--libci-color-text-tertiary);
  font-size: var(--text-base);
}
</style>
