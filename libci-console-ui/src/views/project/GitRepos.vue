<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import { projectNotLoadedError } from "@/shared/http/error";
import type { SortableEvent } from "sortablejs";
import type { GitRepoBrief, GitRepoCardData } from "@/api/schema";
import type { Page } from "@/shared/contract";
import { useSortable } from "@vueuse/integrations/useSortable";
import { computed, onMounted, reactive, ref, watch } from "vue";
import { useI18n } from "vue-i18n";
import { useRouter } from "vue-router";
import IconLucideGripVertical from "~icons/lucide/grip-vertical";

import IconLucidePin from "~icons/lucide/pin";
import IconLucideZap from "~icons/lucide/zap";
import { GitReposApi, ProjectGitReposApi } from "@/api";
import { useGitRepoQuickLinkCleanup, useGitRepoStar, useProjectScope } from "@/composables";
import { useBus } from "@/shared/composables/useBus";
import { notifyError, useFeedback } from "@/shared/composables/useFeedback";
import { useFetch } from "@/shared/composables/useFetch";
import { useMutation } from "@/shared/composables/useMutation";
import { usePageTitle } from "@/shared/composables/usePageTitle";
import { useGridColumnCount } from "@/shared/composables/useGridColumnCount";
import { ProjScope } from "@/domain/project-scopes";
import { projectGitRepoPath } from "@/router/projectRoutes";
import { consumePendingQuickLink } from "@/shared/oauth/gitea";
import { consumePendingQuickLink as consumeGitLabPendingQuickLink } from "@/shared/oauth/gitlab";
import { fromPromise } from "@/shared/source";
import { mergeOffsetPage } from "@/shared/table/merge";
import { useProjectStore } from "@/stores/project";
import { PROJECT_GIT_REPO_PIN_LIMIT, useProjectGitRepoPinsStore } from "@/stores/projectGitRepoPins";
import CtaCard from "@/components/ui/CtaCard.vue";
import GitRepoLifecycleDrawer from "@/views/project/components/GitRepoLifecycleDrawer.vue";
import GitRepoQuickLinkDrawer from "@/views/project/components/GitRepoQuickLinkDrawer.vue";

const projectStore = useProjectStore();
const router = useRouter();
const bus = useBus();
const { t } = useI18n();
usePageTitle(() => (projectStore.fullPath ? `${t("feat.nav.gitRepos")} - ${projectStore.fullPath}` : null));
const { message, modal } = useFeedback();

const manageCode = ProjScope.GitRepoManageIntegration;
const scope = useProjectScope();
const projectArchived = computed(() => projectStore.brief?.archived === true);

const filters = reactive({ q: "" });

// Must stay the paged search: the list endpoint returns a lite VO without starred / orgPath.
const REPO_PAGE_SIZE = 24;
const repoPage = ref(1);
const repoRows = ref<GitRepoBrief[]>([]);
const repoTotal = ref(0);

async function fetchRepoPage(): Promise<Page<GitRepoBrief>> {
  return await ProjectGitReposApi.search({
    projectId: projectStore.projectId ?? 0,
    page: { page: repoPage.value, size: REPO_PAGE_SIZE },
    body: { q: filters.q || undefined },
  });
}

const reposFetch = useFetch<Page<GitRepoBrief>>(() => fromPromise(fetchRepoPage()), {
  errorsToCaller: true,
  onSuccess: page => {
    repoTotal.value = page.meta.total;
    repoRows.value = mergeOffsetPage(repoRows.value, page.rows, page.meta.page, page.meta.size);
  },
});

function reloadRepos(): Promise<unknown> {
  repoPage.value = 1;
  return reposFetch.run({});
}

async function loadMoreRepos() {
  const target = repoPage.value + 1;
  repoPage.value = target;
  await reposFetch.run({});
  if (reposFetch.error.value) {
    repoPage.value = target - 1;
  }
}

watch(
  [() => projectStore.projectId, filters],
  () => {
    if (projectStore.projectId != null) {
      void reloadRepos();
    }
  },
  { immediate: true },
);

const pinStore = useProjectGitRepoPinsStore();
if (projectStore.projectId != null) {
  pinStore.ensureLoaded(projectStore.projectId);
}

// Pinned repos must be excluded here, or they render twice.
const mainRepos = computed<GitRepoBrief[]>(() => repoRows.value.filter(r => !pinStore.isPinned(r.id)));

const reposLoading = computed(() => reposFetch.loading.value && repoRows.value.length === 0);
const reposError = computed(() => (repoRows.value.length === 0 ? reposFetch.error.value : undefined));
const hasMoreRepos = computed(() => repoRows.value.length < repoTotal.value);
const loadingMoreRepos = computed(() => reposFetch.loading.value && repoRows.value.length > 0);
const loadMoreError = computed(() => (repoRows.value.length > 0 ? (reposFetch.error.value ?? null) : null));

const emptyMessage = computed(() => {
  if (filters.q) {
    return t("feat.projectGitRepos.empty.noMatch");
  }
  if (repoRows.value.length) {
    return t("feat.projectGitRepos.empty.allPinned");
  }
  return t("feat.projectGitRepos.empty.none");
});

const atPinLimit = computed(() => pinStore.rows.length >= PROJECT_GIT_REPO_PIN_LIMIT);

// onUpdate must stay a noop: only onEnd computes the ordered ids, avoiding a double apply.
const pinnedGridEl = ref<HTMLElement | null>(null);

function onPinSortEnd(evt: SortableEvent) {
  const { oldIndex, newIndex } = evt;
  if (oldIndex == null || newIndex == null || oldIndex === newIndex) {
    return;
  }
  const ids = pinStore.rows.map(r => r.id).filter((id): id is number => id != null);
  const [moved] = ids.splice(oldIndex, 1);
  if (moved == null) {
    return;
  }
  ids.splice(newIndex, 0, moved);
  const projectId = writableProjectId();
  if (projectId == null) {
    return;
  }
  void pinStore.reorder(projectId, ids);
}

useSortable(pinnedGridEl, pinStore.rows, {
  handle: ".libci-pin-drag-handle",
  draggable: ".libci-pin-item",
  watchElement: true,
  onUpdate: () => {},
  animation: 160,
  ghostClass: "libci-pin-ghost",
  chosenClass: "libci-pin-chosen",
  dragClass: "libci-pin-drag",
  onEnd: onPinSortEnd,
});

const excludeIds = computed(() => pinStore.rows.map(r => r.id).filter((id): id is number => id != null));

function onPickRepo(repo: GitRepoCardData) {
  const projectId = writableProjectId();
  if (projectId == null) {
    return;
  }
  void pinStore.togglePin(projectId, repo);
}

const colCount = useGridColumnCount(pinnedGridEl, 260);

const pinWide = computed(() => pinStore.rows.length === 0 || pinStore.rows.length % colCount.value === 0);

function openRepoHome(row: GitRepoCardData) {
  const fullPath = scope.brief?.fullPath;
  if (fullPath) {
    void router.push(projectGitRepoPath(fullPath, row.id));
  }
}

function handleTogglePin(row: GitRepoCardData) {
  const projectId = writableProjectId();
  if (projectId == null) {
    return;
  }
  void pinStore.togglePin(projectId, row);
}

// Never write to 0: when the brief is not loaded, tell the user instead.
function writableProjectId(): number | null {
  const projectId = projectStore.projectId;
  if (projectId == null) {
    notifyError(projectNotLoadedError());
    return null;
  }
  return projectId;
}

function retryPins(): Promise<unknown> {
  const projectId = projectStore.projectId;
  return projectId == null ? Promise.reject(projectNotLoadedError()) : pinStore.load(projectId);
}

function onRepoSaved() {
  void reloadRepos();
}

const showQuickLink = ref(false);
const pendingInstanceId = ref<string | null>(null);

function openQuickLink() {
  if (projectArchived.value) {
    return;
  }
  pendingInstanceId.value = null;
  showQuickLink.value = true;
}

onMounted(() => {
  const pending = consumePendingQuickLink() ?? consumeGitLabPendingQuickLink();
  if (!projectArchived.value && pending && pending.projectId === projectStore.projectId) {
    pendingInstanceId.value = pending.gitInstanceId;
    showQuickLink.value = true;
  }
});

const { needsCleanup, cleanupForUnbind } = useGitRepoQuickLinkCleanup();

type LifecycleMode = "archive" | "unbind";
const showLifecycle = ref(false);
const lifecycleMode = ref<LifecycleMode>("archive");
// The drawer stays mounted: keep a harmless placeholder until a real row is picked.
const lifecycleRepo = ref<GitRepoCardData>({ id: 0, projectId: 0, name: "", path: "" });

function openLifecycle(row: GitRepoCardData, mode: LifecycleMode): void {
  if (projectArchived.value) {
    return;
  }
  lifecycleRepo.value = row;
  lifecycleMode.value = mode;
  showLifecycle.value = true;
}

function onLifecycleCompleted(): void {
  void reloadRepos();
}

function unbindCleanup(): Promise<void> {
  return cleanupForUnbind(lifecycleRepo.value);
}

function handleRemove(row: GitRepoCardData): void {
  openLifecycle(row, "unbind");
}

function handleArchive(row: GitRepoCardData): void {
  openLifecycle(row, "archive");
}

const unarchiveMutation = useMutation<string, void>(id => GitReposApi.unarchive({ repoId: id }), {
  onSuccess: () => {
    message({ kind: "success", message: t("feat.projectGitRepos.feedback.unarchived.title") });
    bus.dataChange.emit("project", { id: projectStore.projectId ?? undefined });
    void reloadRepos();
  },
});

async function handleUnarchive(row: GitRepoCardData): Promise<boolean> {
  if (projectArchived.value) {
    return false;
  }
  // Unarchive deliberately bypasses the lifecycle drawer: revoked credentials and subscriptions are not restored.
  const confirmed = await modal({
    type: "warning",
    title: t("feat.projectGitRepos.lifecycle.unarchive.confirm.title"),
    message: t("feat.projectGitRepos.lifecycle.unarchive.confirm.message", { name: row.name ?? row.path }),
    confirmText: t("base.action.unarchive.label"),
  });
  if (!confirmed) {
    return false;
  }
  const result = await unarchiveMutation.run(String(row.id));
  return result.ok;
}

const { toggle: handleToggleStar } = useGitRepoStar();
</script>

<template>
  <section class="libci-page project-repos">
    <PageHeader :desc="t('feat.projectGitRepos.desc')" :title="t('feat.nav.gitRepos')" />

    <div v-if="pinStore.loadError" class="libci-repo-pinned">
      <WidgetState :error="pinStore.loadError" :retry="retryPins" kind="error" />
    </div>

    <div v-else class="libci-repo-pinned">
      <div ref="pinnedGridEl" class="libci-project-grid">
        <div v-for="repo in pinStore.rows" :key="repo.id" class="libci-pin-item">
          <NButton
            :aria-label="t('feat.projectGitRepos.dragHandle.label')"
            :title="t('feat.projectGitRepos.dragHandle.label')"
            class="libci-pin-drag-handle"
            quaternary
          >
            <IconLucideGripVertical />
          </NButton>
          <GitRepoCard
            :elevated="true"
            :pinned="true"
            :repo="repo"
            @archive="handleArchive"
            @open="openRepoHome"
            @pin="handleTogglePin"
            @star="handleToggleStar"
            @unarchive="handleUnarchive"
            @unbind="handleRemove"
          />
        </div>
        <div
          v-if="pinStore.rows.length < PROJECT_GIT_REPO_PIN_LIMIT"
          :class="{ 'libci-pin-cta--wide': pinWide }"
          class="libci-pin-cta"
        >
          <GitRepoPinPopselect :exclude-ids="excludeIds" @pick="onPickRepo">
            <CtaCard :label="t('base.action.add.label')" :wide="pinWide">
              <template #icon>
                <IconLucidePin />
              </template>
            </CtaCard>
          </GitRepoPinPopselect>
        </div>
      </div>
    </div>

    <div class="libci-panel">
      <div class="libci-toolbar">
        <div class="libci-filters">
          <KeywordsSearch v-model="filters.q" />
        </div>
        <div class="libci-actions">
          <ActionButton
            :access-decision="() => (projectArchived ? t('base.status.archivedReadonly') : scope.can(manageCode))"
            :icon="IconLucideZap"
            tone="brand"
            @click="openQuickLink"
          >
            {{ t("feat.projectGitRepos.quickLink.trigger.label") }}
          </ActionButton>
        </div>
      </div>

      <WidgetState v-if="reposLoading" kind="loading" />
      <WidgetState v-else-if="reposError" :error="reposError" :retry="reloadRepos" kind="error" />
      <WidgetState v-else-if="mainRepos.length === 0" :message="emptyMessage" kind="empty" />
      <template v-else>
        <div class="libci-project-grid">
          <GitRepoCard
            v-for="repo in mainRepos"
            :key="repo.id"
            :pin-disabled="atPinLimit"
            :repo="repo"
            @archive="handleArchive"
            @open="openRepoHome"
            @pin="handleTogglePin"
            @star="handleToggleStar"
            @unarchive="handleUnarchive"
            @unbind="handleRemove"
          />
        </div>

        <LoadMoreBar
          :count="t('feat.projectGitRepos.count', { shown: repoRows.length, total: repoTotal })"
          :error="loadMoreError"
          :has-more="hasMoreRepos"
          :label="t('feat.projectGitRepos.action.loadMore.label')"
          :loading="loadingMoreRepos"
          @load="loadMoreRepos"
        />
      </template>

      <GitRepoQuickLinkDrawer v-model:show="showQuickLink" :git-instance-id="pendingInstanceId" @saved="onRepoSaved" />
    </div>

    <GitRepoLifecycleDrawer
      v-model:show="showLifecycle"
      :before-unbind="needsCleanup(lifecycleRepo) ? unbindCleanup : undefined"
      :mode="lifecycleMode"
      :repo="lifecycleRepo"
      @completed="onLifecycleCompleted"
    />
  </section>
</template>

<style scoped>
/* Pinned group must stay scoped so other pages do not inherit the class. */
.libci-repo-pinned {
  margin-bottom: var(--space-lg);
}

/* The wrapped repo card must fill the grid cell without overflowing its width. */
.libci-pin-item > .libci-repo-card {
  flex: 1 1 auto;
  min-width: 0;
}
</style>
