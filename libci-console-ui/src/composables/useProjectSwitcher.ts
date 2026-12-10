/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { Page, Pageable } from "@/shared/contract";
import type { ProjectLiteVO, ProjectVO } from "@/api/schema";
import { computed, ref } from "vue";
import { ProjectsApi, ProjectStarsApi } from "@/api";
import { useStarToggle } from "@/composables";
import { useFetch } from "@/shared/composables/useFetch";
import { fromPromise } from "@/shared/source";
import { usePinsStore } from "@/stores/pins";
import { useProjectStore } from "@/stores/project";

export interface SwitcherRow {
  id: number;
  name: string;
  fullPath: string;
  starred: boolean;
  pinned: boolean;
  archived: boolean;
}

export type SwitcherTab = "all" | "star";

const SWITCHER_PAGE_SIZE = 200;
// Guard against a broken `total` turning this into an unbounded request loop.
const SWITCHER_MAX_PAGES = 10;

/**
 * The switcher filters locally, so it needs the whole list: a single 200-row page silently hid projects beyond it.
 * Pages are fetched until `total` is covered (bounded), then merged into one page for `useFetch`.
 */
export async function fetchAllProjects(
  search: (args: { page: Pageable; body: Record<string, never> }) => Promise<Page<ProjectVO>>,
): Promise<Page<ProjectVO>> {
  const rows: ProjectVO[] = [];
  for (let pageNo = 1; pageNo <= SWITCHER_MAX_PAGES; pageNo++) {
    const res = await search({
      page: { page: pageNo, size: SWITCHER_PAGE_SIZE, sort: ["updatedAt"], order: "desc" },
      body: {},
    });
    rows.push(...res.rows);
    if (res.rows.length < SWITCHER_PAGE_SIZE || rows.length >= res.meta.total) {
      return { rows, meta: { page: 1, size: SWITCHER_PAGE_SIZE, total: res.meta.total } };
    }
  }
  return { rows, meta: { page: 1, size: SWITCHER_PAGE_SIZE, total: rows.length } };
}

export function useProjectSwitcher() {
  const projectStore = useProjectStore();
  const pins = usePinsStore();
  void pins.ensureLoaded();

  const currentFullPath = computed(() => projectStore.fullPath ?? "");
  const pinnedIds = computed(() => pins.ids);

  const query = ref("");
  // Local override of the star state: must survive filter refreshes, or optimistic updates are lost.
  const starOverride = ref<Record<number, boolean>>({});

  const projectsFetch = useFetch(() => fromPromise(fetchAllProjects(args => ProjectsApi.search(args).toPromise())), {
    errorsToCaller: true,
  });
  const projects = computed(() => projectsFetch.lastData.value?.rows ?? []);
  const briefMap = computed<Record<number, ProjectVO>>(() => {
    const m: Record<number, ProjectVO> = {};
    for (const p of projects.value) {
      if (p.id != null) {
        m[p.id] = p;
      }
    }
    return m;
  });
  const loading = projectsFetch.loading;
  const error = projectsFetch.error;

  async function load() {
    await projectsFetch.run();
    const server = briefMap.value;
    const kept: Record<number, boolean> = {};
    for (const [key, value] of Object.entries(starOverride.value)) {
      const id = Number(key);
      const brief = server[id];
      if (brief != null && !!brief.starred === value) {
        continue;
      }
      kept[id] = value;
    }
    if (Object.keys(kept).length !== Object.keys(starOverride.value).length) {
      starOverride.value = kept;
    }
  }

  function starOf(id: number, fallback: boolean): boolean {
    const o = starOverride.value[id];
    return o ?? fallback;
  }

  const allRows = computed<SwitcherRow[]>(() =>
    projects.value
      .filter(p => p.id != null)
      .map(p => ({
        id: p.id as number,
        name: p.name ?? "",
        fullPath: p.fullPath,
        starred: starOf(p.id as number, !!p.starred),
        pinned: p.id != null && pinnedIds.value.has(p.id),
        archived: !!p.archived,
      })),
  );

  const keyword = computed(() => query.value.trim().toLowerCase());

  function matchQuery(r: SwitcherRow): boolean {
    if (!keyword.value) {
      return true;
    }
    return r.name.toLowerCase().includes(keyword.value) || r.fullPath.toLowerCase().includes(keyword.value);
  }

  const matchedRows = computed(() => allRows.value.filter(matchQuery));

  const pinnedRows = computed<SwitcherRow[]>(() =>
    pins.rows
      .filter((p): p is ProjectLiteVO & { id: number } => p.id != null)
      .map(lite => {
        const b = briefMap.value[lite.id];
        return {
          id: lite.id,
          name: lite.name ?? b?.name ?? "",
          fullPath: lite.fullPath ?? b?.fullPath ?? "",
          starred: starOf(lite.id, b?.starred ?? false),
          pinned: true,
          archived: !!b?.archived,
        };
      })
      .filter(matchQuery),
  );

  const otherRows = computed(() => matchedRows.value.filter(r => !r.pinned));
  const starRows = computed(() => matchedRows.value.filter(r => r.starred));

  const tab = ref<SwitcherTab>("all");

  function togglePin(row: SwitcherRow): Promise<void> {
    const base: ProjectLiteVO = pins.rows.find(p => p.id === row.id) ?? {
      id: row.id,
      fullPath: row.fullPath,
      name: row.name,
    };
    return pins.togglePin(base);
  }

  const { toggle: toggleStar } = useStarToggle<SwitcherRow>({
    starred: r => r.starred,
    setStarred: (r, v) => {
      starOverride.value = { ...starOverride.value, [r.id]: v };
    },
    write: async (r, next) => {
      if (next) {
        await ProjectStarsApi.add({ projectId: r.id });
      } else {
        await ProjectStarsApi.remove({ projectId: r.id });
      }
    },
  });

  return {
    currentFullPath,
    query,
    loading,
    error,
    tab,
    pinnedRows,
    otherRows,
    starRows,
    load,
    togglePin,
    toggleStar,
    reorder: pins.reorder,
  };
}
