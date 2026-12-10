<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { ProjectFilter, ProjectSpaceVO, ProjectVO } from "@/api/schema";
import type { SpaceNode } from "@/domain/space-tree";
import { buildSpaceTree } from "@/domain/space-tree";
import { storeToRefs } from "pinia";
import { computed, onMounted, ref } from "vue";

import { useI18n } from "vue-i18n";
import { useRouter } from "vue-router";
import IconLucidePlus from "~icons/lucide/plus";
import { ProjectsApi, ProjectSpacesApi } from "@/api";

import { useProjectStar } from "@/composables";
import { useFetch } from "@/shared/composables/useFetch";
import { useBus } from "@/shared/composables/useBus";
import LcTableToolbar from "@/shared/table/LcTableToolbar.vue";
import LcTableToolbarFilter from "@/shared/table/LcTableToolbarFilter.vue";
import { mergeOffsetPage } from "@/shared/table/merge";
import { projectHomePath } from "@/router/projectRoutes";
import { useOffsetTableSource } from "@/shared/table/source";
import { useAuthStore } from "@/stores/auth";
import { PIN_LIMIT, usePinsStore } from "@/stores/pins";
import CtaCard from "@/components/ui/CtaCard.vue";

const { t } = useI18n();
const router = useRouter();
const authStore = useAuthStore();

const pins = usePinsStore();
const { rows: pinnedRows } = storeToRefs(pins);
const { isPinned, togglePin } = pins;
const { toggle: toggleStar } = useProjectStar();

void pins.ensureLoaded();

const PAGE_SIZE = 12;

const selectedSpaceId = ref<number | null>(null);

const loadedRows = ref<ProjectVO[]>([]);
const total = ref(0);

const table = useOffsetTableSource<ProjectVO, ProjectFilter>({
  rowKey: "id",
  // spaceId / spaceIds must be declared here, otherwise the wire never writes them into the body.
  filters: { q: "", visibilities: [], spaceId: null, spaceIds: [] },
  initialSize: PAGE_SIZE,
  initialSort: ["updatedAt"],
  initialOrder: "desc",
  fetch: ({ page, filter }) => ProjectsApi.search({ page, body: filter }),
  onLoaded: page => {
    total.value = page.meta.total;
    loadedRows.value = mergeOffsetPage(loadedRows.value, page.rows, page.meta.page, page.meta.size);
  },
});

const projectQuery = computed<string>({
  get: () => table.filters.q ?? "",
  set: v => {
    table.filters.q = v;
  },
});

const projectRows = computed(() => loadedRows.value);
const projectsLoading = computed(() => table.isInitialLoading.value && loadedRows.value.length === 0);
const projectsError = computed(() => (loadedRows.value.length === 0 ? table.error.value : undefined));

const hasMore = computed(() => table.pager.hasNext.value);
const loadingMore = computed(() => table.isRefreshing.value);
const loadMoreError = computed(() => (loadedRows.value.length > 0 ? (table.error.value ?? null) : null));

function loadMore() {
  table.nextPage?.();
}

const showCreate = ref(false);

const isFiltered = computed(() => projectQuery.value.trim().length > 0 || selectedSpaceId.value != null);

function openProject(p: { fullPath?: string | null }) {
  if (p.fullPath) {
    void router.push(projectHomePath(p.fullPath));
  }
}

const spaceFetch = useFetch(() => ProjectSpacesApi.list({}), { immediate: true });
const allSpaces = computed<ProjectSpaceVO[]>(() => spaceFetch.lastData.value ?? []);
const spaceTree = computed(() => buildSpaceTree<ProjectSpaceVO>(allSpaces.value));

const { dataChange } = useBus();
dataChange.on("space", () => {
  void spaceFetch.run();
  table.reload();
});
dataChange.on("project", () => table.reload());

function collectDescendantIds(nodes: SpaceNode<ProjectSpaceVO>[], rootId: number): number[] {
  const find = (list: SpaceNode<ProjectSpaceVO>[]): SpaceNode<ProjectSpaceVO> | null => {
    for (const n of list) {
      if (n.id === rootId) {
        return n;
      }
      const hit = n.children?.length ? find(n.children) : null;
      if (hit) {
        return hit;
      }
    }
    return null;
  };
  const root = find(nodes);
  if (!root?.children?.length) {
    return [];
  }
  const out: number[] = [];
  const walk = (n: SpaceNode<ProjectSpaceVO>) => {
    if (n.id != null) {
      out.push(n.id);
    }
    n.children?.forEach(walk);
  };
  root.children.forEach(walk);
  return out;
}

function selectSpace(spaceId: number | null) {
  selectedSpaceId.value = spaceId;
  if (spaceId == null) {
    table.setFilter({ spaceId: undefined, spaceIds: [] });
  } else {
    const ids = [spaceId, ...collectDescendantIds(spaceTree.value, spaceId)];
    table.setFilter({ spaceId: undefined, spaceIds: ids });
  }
  table.reload();
}

onMounted(() => {
  table.reload();
});
</script>

<template>
  <section class="libci-panel libci-landing__projects">
    <div class="libci-landing__toolbar-row">
      <SpacePathBar :selected-id="selectedSpaceId" :tree="spaceTree" @select="selectSpace" />

      <LcTableToolbar :clearable="false" :source="table" class="libci-landing__search">
        <LcTableToolbarFilter name="q">
          <KeywordsSearch v-model="projectQuery" />
        </LcTableToolbarFilter>
      </LcTableToolbar>
    </div>

    <WidgetState v-if="projectsLoading" kind="loading" />
    <WidgetState v-else-if="projectsError" :error="projectsError" :retry="table.refresh" center kind="error" />
    <template v-else>
      <WidgetState
        v-if="projectRows.length === 0"
        :message="t(isFiltered ? 'feat.home.projects.empty.noMatch' : 'feat.home.projects.emptyHint')"
        kind="empty"
      />
      <div class="libci-project-grid">
        <ProjectCard
          v-for="p in projectRows"
          :key="p.id"
          :pin-disabled="!isPinned(p.id) && pinnedRows.length >= PIN_LIMIT"
          :pinned="isPinned(p.id)"
          :project="p"
          @open="openProject"
          @pin="togglePin"
          @star="toggleStar"
        />
        <CtaCard
          v-if="authStore.isLoggedIn && !isFiltered"
          :label="t('feat.home.projects.createProject')"
          @click="showCreate = true"
        >
          <template #icon>
            <IconLucidePlus />
          </template>
        </CtaCard>
      </div>

      <LoadMoreBar
        :count="t('feat.home.projects.count', { shown: projectRows.length, total })"
        :error="loadMoreError"
        :has-more="hasMore"
        :label="t('feat.home.projects.action.loadMore.label')"
        :loading="loadingMore"
        @load="loadMore"
      />
    </template>

    <ProjectCreateDrawer v-model:show="showCreate" mode="user" />
  </section>
</template>

<style scoped>
.libci-landing__projects {
  padding: var(--space-sm);
}

.libci-landing__toolbar-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-md);
  margin-bottom: var(--space-md);
}

.libci-landing__toolbar-row .libci-space-pathbar {
  flex: 1 1 auto;
  min-width: 0;
}

/* LcTableToolbar's own border / bottom margin must be stripped: an inline row needs no divider. */
.libci-landing__search {
  flex: 0 0 auto;
  border-bottom: none;
  margin-bottom: 0;
  padding-bottom: 0;
}
</style>
