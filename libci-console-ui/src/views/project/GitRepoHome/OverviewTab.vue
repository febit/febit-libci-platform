<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { Component } from "vue";
import { computed, ref, watch } from "vue";
import type { GitCommitLiteVO, GitRefKind, GitRefQueryForm, GitRefVO, GitRepoBrief, PipelineVO } from "@/api/schema";
import type { GitCommitRow } from "@/domain/git-commit";
import type { AccessDecision } from "@/domain/permission";
import { higherPermissionDecision } from "@/domain/permission";
import type { Page } from "@/shared/contract";
import { NInput, NSelect } from "naive-ui";
import { useRoute, useRouter } from "vue-router";
import IconLucideDatabase from "~icons/lucide/database";
import IconLucideGitBranch from "~icons/lucide/git-branch";
import IconLucideGitCommit from "~icons/lucide/git-commit";
import IconLucidePlay from "~icons/lucide/play";
import IconLucideRefreshCw from "~icons/lucide/refresh-cw";
import IconLucideSettings2 from "~icons/lucide/settings-2";
import IconLucideTag from "~icons/lucide/tag";
import { GitRepoCommitApi, GitRepoRefApi, PipelinesApi } from "@/api";
import { useProjectNav, useProjectScope, useRealtimePipelines } from "@/composables";
import { useFeedback } from "@/shared/composables/useFeedback";
import { useFetch } from "@/shared/composables/useFetch";
import { mergeQueryPatch, queryPositiveInt, queryString, sameQuery } from "@/shared/table/urlSync";
import { commitRunStatusBySha } from "@/domain/commit-runs";
import { gitInstanceKindMeta } from "@/components/meta/enums";
import type { RefSource } from "@/domain/git-ref";
import { fullRefOf, gitDataSourceOf } from "@/domain/git-ref";
import { isPipelineActive } from "@/domain/pipeline";
import { pipelineTriggeredNotice } from "@/components/meta/pipeline";
import { ProjScope } from "@/domain/project-scopes";
import { projectGitRepoPath } from "@/router/projectRoutes";
import { fromPromise } from "@/shared/source";
import PipelineTriggerDrawer from "@/views/project/components/PipelineTriggerDrawer.vue";
import CommitsWidget from "./CommitsWidget.vue";

const props = defineProps<{ repo: GitRepoBrief }>();

const COMMIT_PAGE_SIZE = 30;
const REMOTE_SOURCE_UNAVAILABLE = "CONSOLE_REMOTE_SOURCE_UNAVAILABLE";

function mergeCommits(prev: GitCommitLiteVO[], next: GitCommitLiteVO[], page: number): GitCommitLiteVO[] {
  if (page <= 1) {
    return next;
  }
  const start = (page - 1) * COMMIT_PAGE_SIZE;
  const nextShas = new Set(next.map(c => c.sha));
  const head = prev.slice(0, start).filter(c => !nextShas.has(c.sha));
  const tail = prev.slice(start + COMMIT_PAGE_SIZE).filter(c => !nextShas.has(c.sha));
  return [...head, ...next, ...tail];
}

const { t } = useI18n();
const feedback = useFeedback();
const project = useProjectScope();
const { goPipeline } = useProjectNav();

const canTrigger = computed<AccessDecision>(() =>
  props.repo.archived
    ? t("feat.projectGitRepoHome.archivedReadonly")
    : higherPermissionDecision(
        project.can(ProjScope.GitRepoTriggerPipeline),
        t("base.action.higherPermission.tooltip"),
      ),
);

const repoId = computed(() => props.repo.id);

const route = useRoute();
const router = useRouter();

function sourceFromQuery(): RefSource {
  const raw = route.query.source;
  const key = Array.isArray(raw) ? raw[0] : raw;
  return key === "remote" ? "remote" : "local";
}

// The URL is the source of truth; an unavailable remote is reported by the backend via the panel error state.
const source = computed<RefSource>({
  get: () => sourceFromQuery(),
  set: value => {
    if (value === source.value) {
      return;
    }
    router.replace({ path: route.path, query: { ...route.query, source: value } }).catch(() => {});
  },
});

function goRepoSettings(): Promise<unknown> {
  const fullPath = project.brief?.fullPath;
  if (!fullPath) {
    return Promise.resolve();
  }
  return router
    .replace({
      path: projectGitRepoPath(fullPath, repoId.value),
      query: { ...route.query, tab: "settings" },
    })
    .catch(() => undefined);
}

const sourceOptions = computed(() => [
  { value: "local", label: t("feat.projectGitRepoHome.overview.source.local"), icon: IconLucideDatabase },
  {
    value: "remote",
    label: t("feat.projectGitRepoHome.overview.source.gitHost"),
    icon: gitInstanceKindMeta(props.repo.instance?.kind).icon,
  },
]);

type OverviewSection = "commits" | "branches" | "tags";
const OVERVIEW_SECTIONS = ["commits", "branches", "tags"] as const;

function sectionFromQuery(): OverviewSection {
  const raw = queryString(route.query.active);
  return OVERVIEW_SECTIONS.find(section => section === raw) ?? "commits";
}

const active = ref<OverviewSection>(sectionFromQuery());

const refsQuery = ref("");
const branchesFetch = useFetch<GitRefVO[]>(
  () =>
    fromPromise(GitRepoRefApi.list({ repoId: String(repoId.value), body: buildRefQueryForm("BRANCH") })).map(
      result => result.rows,
    ),
  { immediate: true, errorsToCaller: true },
);
const tagsFetch = useFetch<GitRefVO[]>(
  () =>
    fromPromise(GitRepoRefApi.list({ repoId: String(repoId.value), body: buildRefQueryForm("TAG") })).map(
      result => result.rows,
    ),
  { immediate: true, errorsToCaller: true },
);

function normalizedRefsQuery(): string | null {
  return refsQuery.value.trim() || null;
}

function buildRefQueryForm(kind: GitRefKind): GitRefQueryForm {
  return {
    source: gitDataSourceOf(source.value),
    kind,
    q: normalizedRefsQuery() ?? undefined,
  };
}

const currentRef = ref<string>("");
const commitPage = ref(1);
refsQuery.value = queryString(route.query.q) ?? "";
currentRef.value = queryString(route.query.ref) ?? "";
commitPage.value = queryPositiveInt(route.query.page) ?? 1;
const commitRows = ref<GitCommitLiteVO[]>([]);
const commitTotal = ref(0);
const commitsFetch = useFetch<Page<GitCommitLiteVO>>(
  () =>
    fromPromise(
      GitRepoCommitApi.search({
        repoId: String(repoId.value),
        page: { page: commitPage.value, size: COMMIT_PAGE_SIZE },
        body: {
          source: gitDataSourceOf(source.value),
          ref: source.value === "remote" ? currentRef.value || null : null,
        },
      }),
    ),
  {
    immediate: true,
    errorsToCaller: true,
    onSuccess: page => {
      commitTotal.value = page.meta.total;
      commitRows.value = mergeCommits(commitRows.value, page.rows ?? [], page.meta.page);
    },
  },
);

const runsFetch = useFetch<PipelineVO[]>(
  () => fromPromise(PipelinesApi.recent({ body: { gitRepoIds: [repoId.value] } })),
  {
    immediate: true,
    errorsToCaller: true,
  },
);

// Subscribe to the pipelines currently listed so a run's status flips live (realtime) instead of only on the
// 10s poll below; the poll stays as a fallback when the websocket is unavailable.
const { snapshotOf, mergePipelineSnapshot } = useRealtimePipelines(
  computed(() => (runsFetch.lastData.value ?? []).map(r => r.id).filter((id): id is number => id != null)),
);
const liveRuns = computed<PipelineVO[]>(() =>
  (runsFetch.lastData.value ?? []).map(r => (r.id != null ? mergePipelineSnapshot(r, snapshotOf(r.id)) : r)),
);
const statusOf = computed(() => commitRunStatusBySha(liveRuns.value));

const RUN_POLL_MS = 10_000;
const hasActiveRun = computed(() => liveRuns.value.some(r => isPipelineActive(r.status)));
useIntervalFn(() => {
  if (hasActiveRun.value && document.visibilityState === "visible") {
    void runsFetch.run();
  }
}, RUN_POLL_MS);

// Panel-level loading on the first load only: a stale-data reload would unmount and rebuild everything.
const loading = computed(
  () =>
    (branchesFetch.lastData.value === undefined && branchesFetch.loading.value)
    || (tagsFetch.lastData.value === undefined && tagsFetch.loading.value)
    || (commitsFetch.lastData.value === undefined && commitsFetch.loading.value)
    || (runsFetch.lastData.value === undefined && runsFetch.loading.value),
);
// Only the active ref tab's own failure may replace that tab; commits stay usable when refs fail.
const error = computed(() =>
  active.value === "commits" ? undefined : active.value === "tags" ? tagsFetch.error.value : branchesFetch.error.value,
);

function reload(): Promise<unknown> {
  return Promise.all([branchesFetch.run(), tagsFetch.run(), reloadCommits(), runsFetch.run()]);
}

function reloadRefs(): Promise<unknown> {
  return Promise.all([branchesFetch.run(), tagsFetch.run()]);
}

// A source switch replaces the whole dataset: dropping the paged rows keeps the other source's commits from lingering.
async function switchSource(): Promise<void> {
  commitPage.value = 1;
  commitRows.value = [];
  commitTotal.value = 0;
  await Promise.all([branchesFetch.run(), tagsFetch.run(), commitsFetch.run()]);
}

watch(source, () => void switchSource());

// Must be debounced: a request per keystroke would saturate Gitea.
const reloadRefsDebounced = useDebounceFn(() => void reloadRefs(), 300);

let lastWrittenQuery: ReturnType<typeof mergeQueryPatch> | undefined;
watch([active, refsQuery, currentRef, commitPage], () => {
  const next = mergeQueryPatch(route.query, {
    active: active.value,
    q: refsQuery.value.trim() || undefined,
    ref: currentRef.value || undefined,
    page: commitPage.value > 1 ? String(commitPage.value) : undefined,
  });
  if (sameQuery(route.query, next)) {
    return;
  }
  lastWrittenQuery = next;
  router.replace({ path: route.path, query: next }).catch(() => {});
});
watch(
  () => route.query,
  query => {
    if (lastWrittenQuery && sameQuery(query, lastWrittenQuery)) {
      return;
    }
    const nextSection = sectionFromQuery();
    const nextQuery = queryString(query.q) ?? "";
    const nextRef = queryString(query.ref) ?? "";
    const nextPage = queryPositiveInt(query.page) ?? 1;
    const queryChanged = nextQuery !== refsQuery.value;
    const commitsChanged = nextRef !== currentRef.value || nextPage !== commitPage.value;
    active.value = nextSection;
    refsQuery.value = nextQuery;
    currentRef.value = nextRef;
    commitPage.value = nextPage;
    lastWrittenQuery = mergeQueryPatch(query, {});
    if (queryChanged) {
      reloadRefsDebounced();
    }
    if (commitsChanged) {
      void reloadCommits(false);
    }
  },
  { deep: true },
);

function onRefsQueryChange(value: string): void {
  refsQuery.value = value;
  reloadRefsDebounced();
}

const branches = computed(() => branchesFetch.lastData.value ?? []);
const tags = computed(() => tagsFetch.lastData.value ?? []);

const commits = computed<GitCommitRow[]>(() =>
  commitRows.value.map(row => ({
    ...row,
    pipelineStatus: row.sha ? statusOf.value.get(row.sha) : undefined,
  })),
);
const commitsTotal = computed(() => commitTotal.value || commits.value.length);
const commitsLoading = computed(() => commitsFetch.loading.value && commitRows.value.length === 0);
const commitsRefreshing = computed(() => commitsFetch.loading.value && commitRows.value.length > 0);
const commitsError = computed(() => (commitRows.value.length === 0 ? commitsFetch.error.value : null));
const hasMoreCommits = computed(() => commitRows.value.length > 0 && commitRows.value.length < commitTotal.value);
const loadMoreError = computed(() => (commitRows.value.length > 0 ? (commitsFetch.error.value ?? null) : null));

// Keep the current list until the new page arrives, or the height collapses and the scroll position is lost; only a failure discards it.
async function reloadCommits(resetPage = true): Promise<unknown> {
  if (resetPage) {
    commitPage.value = 1;
  }
  const data = await commitsFetch.run();
  if (commitsFetch.error.value) {
    commitRows.value = [];
  }
  return data;
}

async function loadMoreCommits(): Promise<void> {
  const target = commitPage.value + 1;
  commitPage.value = target;
  await commitsFetch.run();
  if (commitsFetch.error.value) {
    commitPage.value = target - 1;
  }
}

const branchOptions = computed(() => [
  { label: t("feat.projectGitRepoHome.overview.defaultBranchOption"), value: "" },
  ...branches.value.filter(b => b.name).map(b => ({ label: b.name as string, value: b.name as string })),
]);

function onRefChange(value: string): void {
  currentRef.value = value;
  void reloadCommits();
}

async function onRefresh(): Promise<void> {
  await Promise.all([runsFetch.run(), active.value === "commits" ? reloadCommits() : reloadRefs()]);
}

// Must prefill the full ref: downstream tells branches from tags by the refs/ prefix.
const showTrigger = ref(false);
const triggerPrefill = ref<{ gitRepoId: string; ref: string; commitSha?: string } | null>(null);

function openTriggerForRef(ref: GitRefVO): void {
  triggerPrefill.value = {
    gitRepoId: String(repoId.value),
    ref: fullRefOf(ref.kind ?? "BRANCH", ref.name ?? ""),
    commitSha: ref.commitSha ?? ref.commit?.sha ?? undefined,
  };
  showTrigger.value = true;
}

// The commit list is scoped by a branch: the filter when set, otherwise the default branch.
// An unknown one stays blank, so the trigger drawer asks for it instead of guessing.
const listRef = computed(() => {
  const branch = currentRef.value || props.repo.defaultBranch || "";
  return branch ? fullRefOf("BRANCH", branch) : "";
});

function openTriggerForCommit(commit: GitCommitLiteVO): void {
  triggerPrefill.value = {
    gitRepoId: String(repoId.value),
    // The commit's ref, never the commit itself: a sha in the ref slot is fetched as refs/heads/<sha>.
    ref: listRef.value,
    commitSha: commit.sha,
  };
  showTrigger.value = true;
}

function onPipelineTriggered(pipeline: PipelineVO): void {
  void reload();
  feedback.notify(pipelineTriggeredNotice(pipeline, goPipeline));
}

const segments = computed<{ value: OverviewSection; label: string; icon: Component }[]>(() => [
  {
    value: "commits",
    label: `${t("feat.projectGitRepoHome.overview.commitsTitle")} (${commitsTotal.value})`,
    icon: IconLucideGitCommit,
  },
  {
    value: "branches",
    label: `${t("feat.projectGitRepoHome.overview.branchTitle")} (${branches.value.length})`,
    icon: IconLucideGitBranch,
  },
  {
    value: "tags",
    label: `${t("feat.projectGitRepoHome.overview.tagTitle")} (${tags.value.length})`,
    icon: IconLucideTag,
  },
]);
const activeRefsFetch = computed(() => (active.value === "branches" ? branchesFetch : tagsFetch));
const activeRefs = computed(() => (active.value === "branches" ? branches.value : tags.value));
const refsRefreshing = computed(() => activeRefsFetch.value.loading.value);
const activeRefIcon = computed(() => (active.value === "branches" ? IconLucideGitBranch : IconLucideTag));
const activeEmptyLabel = computed(() => {
  if (refsQuery.value.trim()) {
    return t("feat.projectGitRepoHome.overview.noMatchRefs");
  }
  return active.value === "branches"
    ? t("feat.projectGitRepoHome.overview.noBranches")
    : t("feat.projectGitRepoHome.overview.noTags");
});
</script>

<template>
  <div class="libci-panel repo-home__panel">
    <div class="libci-toolbar">
      <div class="libci-filters">
        <SegmentedSwitcher v-model="active" :options="segments" variant="filter" />
        <SegmentedSwitcher v-model="source" :options="sourceOptions" variant="filter" />
      </div>
      <div class="libci-actions">
        <span v-if="active === 'commits' && source === 'local'" class="libci-muted">
          {{ t("feat.projectGitRepoHome.overview.source.localNoBranchFilter") }}
        </span>
        <NSelect
          v-else-if="active === 'commits'"
          :aria-label="t('feat.projectGitRepoHome.overview.branchTitle')"
          :options="branchOptions"
          :value="currentRef"
          class="repo-home__branch-select"
          @update:value="onRefChange"
        />
        <NInput
          v-else
          :placeholder="t('feat.projectGitRepoHome.overview.filterRefs')"
          :value="refsQuery"
          class="repo-home__refs-filter"
          clearable
          @update:value="onRefsQueryChange"
        />
        <ActionButton
          :action="onRefresh"
          :icon="IconLucideRefreshCw"
          :label="t('feat.projectGitRepoHome.overview.refresh')"
          tone="neutral"
        />
      </div>
    </div>

    <div class="repo-home__section">
      <WidgetState v-if="loading" class="repo-home__loading" kind="loading" />
      <WidgetState v-else-if="error" :error="error" :retry="reload" kind="error">
        <template #actions>
          <ActionButton
            v-if="error.code === REMOTE_SOURCE_UNAVAILABLE"
            :icon="IconLucideSettings2"
            :label="t('feat.projectGitRepoHome.overview.source.configure')"
            size="tiny"
            tone="neutral"
            @click="goRepoSettings"
          />
        </template>
      </WidgetState>
      <template v-else>
        <template v-if="active === 'commits'">
          <LcInlineError
            v-if="runsFetch.error.value"
            :error="runsFetch.error.value"
            :retry="() => void runsFetch.run()"
          />
          <CommitsWidget
            :can-trigger="canTrigger"
            :commits="commits"
            :error="commitsError"
            :loading="commitsLoading"
            :refreshing="commitsRefreshing"
            @reload="reloadCommits"
            @trigger="openTriggerForCommit"
          />

          <LoadMoreBar
            :count="t('feat.projectGitRepoHome.overview.commitCount', { shown: commits.length, total: commitsTotal })"
            :error="loadMoreError"
            :has-more="hasMoreCommits"
            :label="t('feat.projectGitRepoHome.overview.loadMore')"
            :loading="commitsRefreshing"
            @load="loadMoreCommits"
          />
        </template>

        <template v-else>
          <div
            v-if="activeRefs.length"
            :aria-busy="refsRefreshing || undefined"
            :class="{ 'libci-compact-list--refreshing': refsRefreshing }"
            class="libci-compact-list"
          >
            <div v-for="r in activeRefs" :key="`${r.kind}:${r.name}`" class="libci-compact-row">
              <span class="libci-compact-item">
                <CommitShaDisplay :sha="r.commit?.sha ?? r.commitSha ?? null" />
                <component :is="activeRefIcon" :size="16" class="repo-home__ref-icon" />
                <CopyableText :value="r.name ?? ''" class="repo-home__ref-name" />
                <!-- Must always render: the flex:1 filler keeps status / time right-aligned without a title. -->
                <span class="libci-compact-title libci-truncate">{{ r.commit?.title ?? r.commitTitle }}</span>
                <PipelineStatusIcon :status="statusOf.get(r.commit?.sha ?? r.commitSha ?? '')" />
                <span v-if="r.commit?.committedAt ?? r.committedAt" class="libci-compact-time">
                  <RelativeTime :value="r.commit?.committedAt ?? r.committedAt" live />
                </span>
              </span>
              <span class="libci-compact-trigger">
                <ActionButton
                  :access-decision="() => canTrigger"
                  :icon="IconLucidePlay"
                  :on-click="() => openTriggerForRef(r)"
                  :tooltip="t('entity.pipeline.action.trigger.label')"
                  size="tiny"
                  tone="teal"
                />
              </span>
            </div>
          </div>
          <WidgetState v-else :message="activeEmptyLabel" kind="empty" />
        </template>
      </template>
    </div>

    <PipelineTriggerDrawer
      v-model:show="showTrigger"
      :access-code="ProjScope.GitRepoTriggerPipeline"
      :prefill="triggerPrefill"
      @saved="onPipelineTriggered"
    />
  </div>
</template>

<style scoped>
/* flex + min-height give the list a definite height so it scrolls under a sticky toolbar. */
.repo-home__section {
  flex: 1 1 auto;
  min-height: 0;
  min-width: 0;
  overflow: auto;
}

.repo-home__ref-icon {
  flex-shrink: 0;
  color: var(--libci-color-text-tertiary);
}

/* Must be a fixed width, not max-width + shrink: keeps the columns on a stable grid. */
.repo-home__ref-name {
  flex-shrink: 0;
  width: 180px;
  min-width: 0;
  font-weight: 600;
}

/* Both toolbar controls must share one width, so switching segments never moves the refresh button. */
.repo-home__branch-select,
.repo-home__refs-filter {
  width: 180px;
}

.repo-home__loading {
  display: flex;
  justify-content: center;
  padding: var(--space-48) 0;
}
</style>
