<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { PipelineStatus, PipelineStub, PipelineVO } from "@/api/schema";
import type { AccessDecision } from "@/domain/permission";
import { higherPermissionDecision } from "@/domain/permission";
import type { PullToLoadExposed } from "@/shared/components/ui/PullToLoad.vue";
import { NTab, NTabs } from "naive-ui";
import { computed, onBeforeUnmount, onMounted, ref, watch } from "vue";
import IconLucideFolderGit2 from "~icons/lucide/folder-git-2";
import IconLucidePlay from "~icons/lucide/play";
import IconLucideRefreshCw from "~icons/lucide/refresh-cw";
import { ProjectPipelinesApi } from "@/api/pipeline";
import { useProjectNav, useProjectScope, useRealtimePipelines } from "@/composables";
import { useFeedback } from "@/shared/composables/useFeedback";
import { usePageTitle } from "@/shared/composables/usePageTitle";
import { cursorRange } from "@/domain/pipeline";
import { pipelineRerunNotice, pipelineTriggeredNotice } from "@/components/meta/pipeline";
import { ProjScope } from "@/domain/project-scopes";
import { logger } from "@/shared/utils/logger";
import { useProjectStore } from "@/stores/project";
import PipelineTriggerDrawer from "./components/PipelineTriggerDrawer.vue";

const props = withDefaults(
  defineProps<{
    gitRepoId?: string;
    mode?: "page" | "embedded";
    initialStatus?: PipelineStatus;
    readonly?: boolean;
  }>(),
  { gitRepoId: undefined, mode: "page", initialStatus: undefined, readonly: false },
);

const { t } = useI18n();
if (props.mode !== "embedded") {
  usePageTitle(() => t("feat.nav.pipelines"));
}

const { goPipeline } = useProjectNav();
const projectStore = useProjectStore();
const project = useProjectScope();
const projectId = computed(() => projectStore.projectId ?? 0);
const feedback = useFeedback();
const PAGE_SIZE = 25;

interface TabDef {
  key: PipelineStatus | "all";
  label: string;
  status?: PipelineStatus;
}

const TAB_DEFS = computed<readonly TabDef[]>(() => [
  { key: "all", label: t("cmp.stat.all") },
  { key: "running", label: t("cmp.stat.running"), status: "running" },
  { key: "success", label: t("cmp.stat.success"), status: "success" },
  { key: "failed", label: t("cmp.stat.failed"), status: "failed" },
  { key: "canceled", label: t("cmp.stat.canceled"), status: "canceled" },
]);

const activeTab = ref<TabDef["key"]>(props.initialStatus ?? "all");
const gitRepoIds = ref<string[]>(props.gitRepoId ? [props.gitRepoId] : []);
// Drill-down from the repo page locks the scope to one repo: the filter is forced.
watch(
  () => props.gitRepoId,
  v => {
    if (v) {
      gitRepoIds.value = [v];
    }
  },
  { immediate: true },
);
const scopedToRepo = computed(() => !!props.gitRepoId);

const counts = ref<Partial<Record<PipelineStatus | "all", number | null>>>({
  all: null,
  running: null,
  success: null,
  failed: null,
  canceled: null,
});

let countsSeq = 0;

function emptyCounts(): Partial<Record<PipelineStatus | "all", number | null>> {
  return { all: null, running: null, success: null, failed: null, canceled: null };
}

async function refreshCounts() {
  const pid = projectId.value;
  if (!pid) {
    return;
  }
  const seq = ++countsSeq;
  try {
    const c = await ProjectPipelinesApi.stats({
      projectId: pid,
      gitRepoIds: gitRepoIds.value.length ? gitRepoIds.value.map(Number) : undefined,
    });
    // Only the latest request may paint: a slow response for an older tab/repo must not overwrite the newer counts.
    if (seq !== countsSeq) {
      return;
    }
    counts.value = {
      all: c.all,
      running: c.running,
      success: c.success,
      failed: c.failed,
      canceled: c.canceled,
    };
  } catch (e) {
    // Keep the previous numbers: blanking them reads as "no pipelines" rather than "unknown".
    logger.warn("pipelines", "Failed to load pipeline statistics", e);
  }
}

let largestIid: number | undefined;
let smallestIid: number | undefined;

async function fetchPipelines(params: {
  projectId: number;
  status?: PipelineStatus;
  afterIid?: number;
  beforeIid?: number;
  limit: number;
}): Promise<PipelineVO[]> {
  return await ProjectPipelinesApi.list({
    projectId: params.projectId,
    limit: params.limit,
    body: {
      status: params.status,
      gitRepoIds: gitRepoIds.value.length ? gitRepoIds.value.map(Number) : undefined,
      afterIid: params.afterIid,
      beforeIid: params.beforeIid,
    },
  });
}

const scroll = ref<PullToLoadExposed<PipelineVO>>();
const rows = computed(() => scroll.value?.rows ?? []);

// Recompute after the window commits: a superseded request must not write cursors for the new filter.
watch(
  rows,
  list => {
    const range = cursorRange(list, row => row.iid);
    largestIid = range.largest;
    smallestIid = range.smallest;
  },
  { immediate: true },
);

// Contract: the caller extracts the pipeline id from its own row set.
const { snapshotOf, mergePipelineSnapshot } = useRealtimePipelines(
  computed(() => rows.value.map(r => r.id).filter((id): id is number => id != null)),
);

const liveRows = computed<PipelineVO[]>(() =>
  rows.value.map(row => {
    if (row.id == null) {
      return row;
    }
    return mergePipelineSnapshot(row, snapshotOf(row.id));
  }),
);

const knownIds = ref<Set<number>>(new Set());
const newIds = ref<Set<number>>(new Set());
let seeded = false;

function markNewPipelines(list: PipelineVO[]) {
  const ids = list.filter(r => r.id != null).map(r => r.id as number);
  if (!seeded) {
    knownIds.value = new Set(ids);
    seeded = true;
    return;
  }
  const fresh = ids.filter(id => !knownIds.value.has(id));
  if (fresh.length === 0) {
    return;
  }
  const nextKnown = new Set(knownIds.value);
  const nextNew = new Set(newIds.value);
  fresh.forEach(id => {
    nextKnown.add(id);
    nextNew.add(id);
  });
  knownIds.value = nextKnown;
  newIds.value = nextNew;
  clearHighlight(fresh);
}

const HIGHLIGHT_MS = 1400;
const highlightTimers = new Set<number>();

function clearHighlight(ids: number[]) {
  const timer = window.setTimeout(() => {
    highlightTimers.delete(timer);
    const after = new Set(newIds.value);
    ids.forEach(id => after.delete(id));
    newIds.value = after;
  }, HIGHLIGHT_MS);
  highlightTimers.add(timer);
}

onBeforeUnmount(() => {
  highlightTimers.forEach(clearTimeout);
  highlightTimers.clear();
});

watch(liveRows, list => markNewPipelines(list), { flush: "post" });

async function fetchInitial(): Promise<PipelineVO[]> {
  if (!projectId.value) {
    return [];
  }
  // Same source as the rows: every list reload (tab switch, refresh button, pull-to-refresh) refreshes the tab
  // counters too, so a stale count cannot sit next to a list that already moved on.
  void refreshCounts();
  const tab = TAB_DEFS.value.find(t => t.key === activeTab.value);
  return await fetchPipelines({
    projectId: projectId.value,
    status: tab?.status,
    limit: PAGE_SIZE,
  });
}

async function fetchNewer(): Promise<PipelineVO[]> {
  if (!projectId.value || largestIid == null) {
    return [];
  }
  const tab = TAB_DEFS.value.find(t => t.key === activeTab.value);
  return await fetchPipelines({
    projectId: projectId.value,
    status: tab?.status,
    afterIid: largestIid,
    limit: PAGE_SIZE,
  });
}

async function fetchOlder(): Promise<PipelineVO[]> {
  if (!projectId.value || smallestIid == null) {
    return [];
  }
  const tab = TAB_DEFS.value.find(t => t.key === activeTab.value);
  return await fetchPipelines({
    projectId: projectId.value,
    status: tab?.status,
    beforeIid: smallestIid,
    limit: PAGE_SIZE,
  });
}

function fetchNewAfterTrigger() {
  return scroll.value?.loadNewer();
}

function onPipelineTriggered(pipeline: PipelineVO) {
  fetchNewAfterTrigger();
  feedback.notify(pipelineTriggeredNotice(pipeline, goPipeline));
}

function onPipelineRerun(stub: PipelineStub | undefined) {
  fetchNewAfterTrigger();
  feedback.notify(pipelineRerunNotice(stub?.pipelineId, goPipeline));
}

onMounted(() => {
  void scroll.value?.refresh();
});
// Declared before the refresh watcher: resets must run first, or the restart below would invalidate its own request.
watch(projectId, () => {
  countsSeq += 1;
  counts.value = emptyCounts();
});

watch([activeTab, gitRepoIds, projectId], () => {
  seeded = false;
  knownIds.value = new Set();
  newIds.value = new Set();
  void scroll.value?.refresh();
});

const isLoading = computed(() => (scroll.value?.loading ?? false) && (scroll.value?.rows.length ?? 0) === 0);
const isEmpty = computed(
  () => !!scroll.value && !(scroll.value.loading ?? false) && (scroll.value.rows?.length ?? 0) === 0,
);

const filterActive = computed(() => activeTab.value !== "all" || (!scopedToRepo.value && gitRepoIds.value.length > 0));

const archivedReadonly = computed(() => props.readonly || project.brief?.archived === true);
const canTrigger = computed<AccessDecision>(() =>
  archivedReadonly.value
    ? t("base.status.archivedReadonly")
    : higherPermissionDecision(project.can(ProjScope.PipelineTrigger), t("base.action.higherPermission.tooltip")),
);

function refreshAction(): Promise<void> {
  return scroll.value?.refresh() ?? Promise.resolve();
}

const showTrigger = ref(false);

function openTrigger() {
  showTrigger.value = true;
}

const selectedPipelineId = ref<number | null>(null);
const detailShow = computed({
  get: () => selectedPipelineId.value != null,
  set: v => {
    if (!v) {
      selectedPipelineId.value = null;
    }
  },
});

function openDetail(pipeline: PipelineVO) {
  selectedPipelineId.value = pipeline.id ?? null;
}
</script>

<template>
  <section class="libci-page pipelines">
    <PageHeader v-if="mode !== 'embedded'" :title="t('feat.nav.pipelines')" />

    <div class="libci-panel libci-panel--table">
      <div class="libci-pipelines__controls">
        <NTabs
          :value="activeTab"
          class="libci-pipelines__tabs"
          type="line"
          @update:value="v => (activeTab = String(v) as TabDef['key'])"
        >
          <NTab v-for="tab in TAB_DEFS" :key="tab.key" :name="tab.key">
            <span class="libci-tab-label">
              {{ tab.label }}
              <span v-if="counts[tab.key] != null" class="libci-tab-count">{{ counts[tab.key] }}</span>
            </span>
          </NTab>
          <template #suffix>
            <GitRepoPopselect v-if="!scopedToRepo" v-model="gitRepoIds" multiple>
              <template #default="{ label }">
                <FilterButton
                  :active="gitRepoIds.length > 0"
                  :icon="IconLucideFolderGit2"
                  :label="label || t('base.action.all.label')"
                />
              </template>
            </GitRepoPopselect>

            <ActionButton
              :action="refreshAction"
              :icon="IconLucideRefreshCw"
              :tooltip="t('base.action.refresh.tooltip')"
              size="small"
              tone="sky"
            />
            <!-- Not `:action`: opening the trigger drawer sends no request, and `:action` would spin then flash a check. -->
            <ActionButton
              :access-decision="() => canTrigger"
              :icon="IconLucidePlay"
              :tooltip="t('entity.pipeline.action.trigger.label')"
              size="small"
              tone="teal"
              @click="openTrigger"
            />
          </template>
        </NTabs>
      </div>

      <div class="libci-viewport">
        <PullToLoad
          ref="scroll"
          :card-height="68"
          :content-padding="'var(--space-xs) var(--space-sm) var(--space-sm)'"
          :fetch-initial="fetchInitial"
          :fetch-newer="fetchNewer"
          :fetch-older="fetchOlder"
          :has-more-by="rows => rows.length === PAGE_SIZE"
          :immediate="false"
          :items="liveRows"
          :key-of="p => p.id ?? 0"
          :row-gap="6"
        >
          <template #default="{ row }">
            <PipelineCard
              :is-new="newIds.has(row.id ?? -1)"
              :pipeline="row"
              :readonly="archivedReadonly"
              @rerun="onPipelineRerun"
              @select="openDetail(row)"
              @updated="refreshAction"
            />
          </template>
        </PullToLoad>

        <div v-if="isLoading" class="libci-pipelines__overlay libci-viewport-state">
          <WidgetState center kind="loading" />
        </div>
        <div v-else-if="scroll?.error" class="libci-pipelines__overlay libci-viewport-state">
          <WidgetState :error="scroll.error" :retry="refreshAction" center kind="error" />
        </div>
        <div v-else-if="isEmpty" class="libci-pipelines__overlay libci-viewport-state">
          <WidgetState
            :message="t(filterActive ? 'cmp.state.noMatchPipeline' : 'cmp.state.noPipeline')"
            center
            kind="empty"
          />
        </div>
      </div>
    </div>
  </section>

  <PipelineTriggerDrawer v-model:show="showTrigger" @saved="onPipelineTriggered" />

  <PipelineDetailDrawer v-model:show="detailShow" :pipeline-id="selectedPipelineId" :readonly="archivedReadonly" />
</template>

<style scoped>
.libci-pipelines__controls {
  display: flex;
  align-items: center;
  padding: 0 var(--space-sm);
  height: var(--libci-bar-h);
  margin-bottom: var(--space-sm);
  border-bottom: 1px solid var(--libci-color-border);
  background: transparent;
}

.libci-pipelines__tabs {
  flex: 1;
  min-width: 0;
  height: 100%;
}

.libci-pipelines__tabs :deep(.n-tabs-nav) {
  height: 100%;
}

/* Toolbar lives in the nav suffix: Naive only pads it, so the controls need the gap themselves. */
.libci-pipelines__tabs :deep(.n-tabs-nav__suffix) {
  gap: var(--space-sm);
}

/* The tab must fill the control bar height. */
.libci-pipelines__tabs :deep(.n-tabs-tab) {
  position: relative;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: var(--space-6);
  min-width: 100px;
  height: 41px;
  padding-inline: var(--space-lg);
  overflow: visible;
}

.libci-pipelines__tabs :deep(.n-tabs-tab__label) {
  display: inline-flex;
  align-items: center;
}

/* Count badge must stay out of flow, otherwise the label is no longer centered. */
.libci-tab-count {
  position: absolute;
  top: 50%;
  left: 100%;
  margin-left: var(--space-6);
  transform: translateY(-50%);
  display: inline-flex;
  align-items: center;
  justify-content: center;
  min-width: 18px;
  padding: 0 var(--space-6);
  height: 18px;
  border-radius: var(--radius-pill);
  font-size: var(--text-xs);
  font-weight: 500;
  text-align: center;
  background: var(--libci-color-bg-hover);
  color: var(--libci-color-text-tertiary);
  font-variant-numeric: tabular-nums;
  white-space: nowrap;
}

.libci-pipelines__tabs :deep(.n-tabs-tab--active) .libci-tab-count {
  background: var(--libci-color-primary-soft);
  color: var(--libci-color-primary);
}

.libci-pipelines__overlay {
  position: absolute;
  inset: 0;
  z-index: 2;
  background: transparent;
}

/* Cards must let the panel background show through. */
.libci-pipeline-card {
  margin-bottom: var(--space-6);
  background: transparent;
}
</style>
