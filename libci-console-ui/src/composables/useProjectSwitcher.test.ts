/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { beforeEach, describe, expect, it, vi } from "vitest";
import { computed, ref } from "vue";
import { fetchAllProjects, useProjectSwitcher } from "@/composables/useProjectSwitcher";

const api = vi.hoisted(() => ({
  search: vi.fn(),
  addStar: vi.fn(async () => undefined),
  removeStar: vi.fn(async () => undefined),
}));

const i18n = vi.hoisted(() => ({ t: vi.fn((key: string) => key) }));
const feedback = vi.hoisted(() => ({ message: vi.fn(), notify: vi.fn() }));

const fetchHandle = {
  lastData: ref<{ rows: unknown[] } | undefined>(undefined),
  loading: computed(() => false),
  error: computed(() => undefined),
  run: vi.fn(async (): Promise<unknown> => undefined),
};

interface PinRow {
  id?: number;
  name?: string;
  fullPath?: string;
}

const pins = {
  ensureLoaded: vi.fn(),
  ids: new Set<number>(),
  rows: [] as PinRow[],
  togglePin: vi.fn(async () => undefined),
  reorder: vi.fn(async () => undefined),
};

const projectStore: { fullPath: string } = { fullPath: "owner/repo" };

vi.mock("@/api", () => ({
  ProjectsApi: { search: api.search },
  ProjectStarsApi: { add: api.addStar, remove: api.removeStar },
  DashboardPinsApi: { list: vi.fn(), set: vi.fn() },
}));
vi.mock("@/shared/composables/useFetch", () => ({
  useFetch: vi.fn(() => fetchHandle),
}));
vi.mock("@/stores/pins", () => ({ usePinsStore: () => pins }));
vi.mock("@/stores/project", () => ({ useProjectStore: () => projectStore }));
vi.mock("vue-i18n", async importOriginal => ({
  ...(await importOriginal<typeof import("vue-i18n")>()),
  useI18n: () => ({ t: i18n.t }),
}));
vi.mock("@/shared/composables/useFeedback", async importOriginal => ({
  ...(await importOriginal<typeof import("@/shared/composables/useFeedback")>()),
  useFeedback: () => ({ message: feedback.message, notify: feedback.notify }),
}));

function search(rows: unknown[]): void {
  fetchHandle.lastData.value = { rows };
  fetchHandle.run.mockResolvedValue({ rows });
}

describe("fetchAllProjects (switcher paginates all projects)", () => {
  it("requests once when results fit one page", async () => {
    const search = vi.fn().mockResolvedValue({ rows: [{ id: 1 }], meta: { page: 1, size: 200, total: 1 } });
    const page = await fetchAllProjects(search);
    expect(search).toHaveBeenCalledTimes(1);
    expect(page.rows).toHaveLength(1);
    expect(page.meta.total).toBe(1);
  });

  it("paginates when first page hits 200 until total is covered", async () => {
    const first = Array.from({ length: 200 }, (_, i) => ({ id: i + 1 }));
    const second = Array.from({ length: 50 }, (_, i) => ({ id: 201 + i }));
    const search = vi
      .fn()
      .mockResolvedValueOnce({ rows: first, meta: { page: 1, size: 200, total: 250 } })
      .mockResolvedValueOnce({ rows: second, meta: { page: 2, size: 200, total: 250 } });

    const page = await fetchAllProjects(search);
    expect(search).toHaveBeenCalledTimes(2);
    expect(page.rows).toHaveLength(250);
    expect(page.meta.total).toBe(250);
  });
});

describe("composables/useProjectSwitcher (header project switcher)", () => {
  beforeEach(() => {
    vi.clearAllMocks();
    pins.ids = new Set<number>();
    pins.rows = [];
    fetchHandle.lastData.value = undefined;
    fetchHandle.run.mockResolvedValue(undefined);
  });

  it("currentFullPath reflects current project store", () => {
    projectStore.fullPath = "owner/repo";
    const sw = useProjectSwitcher();
    expect(sw.currentFullPath.value).toBe("owner/repo");
  });

  it("setup triggers pins.ensureLoaded (idempotent load entry)", () => {
    useProjectSwitcher();
    expect(pins.ensureLoaded).toHaveBeenCalled();
  });

  it("tab defaults to all", () => {
    const sw = useProjectSwitcher();
    expect(sw.tab.value).toBe("all");
  });

  it("load fetches via useFetch and fills otherRows", async () => {
    search([{ id: 1, name: "A", fullPath: "o/A", starred: false }]);
    const sw = useProjectSwitcher();

    await sw.load();

    expect(fetchHandle.run).toHaveBeenCalled();
    expect(sw.loading.value).toBe(false);
    expect(sw.otherRows.value).toHaveLength(1);
    expect(sw.otherRows.value[0]).toMatchObject({ id: 1, name: "A", fullPath: "o/A" });
  });

  it("pinned projects from pins store merge into pinnedRows with star state from brief", async () => {
    pins.ids = new Set([2]);
    pins.rows = [{ id: 2, name: "B", fullPath: "o/B" }];
    search([{ id: 2, name: "B", fullPath: "o/B", starred: true }]);

    const sw = useProjectSwitcher();
    await sw.load();

    expect(sw.pinnedRows.value).toHaveLength(1);
    expect(sw.pinnedRows.value[0]).toMatchObject({ id: 2, pinned: true, starred: true });
  });

  it("keyword filter is case-insensitive for name / full path", async () => {
    search([
      { id: 1, name: "Alpha", fullPath: "o/Alpha", starred: false },
      { id: 3, name: "Beta", fullPath: "o/Beta", starred: false },
    ]);
    const sw = useProjectSwitcher();
    await sw.load();

    sw.query.value = "alpha";
    expect(sw.otherRows.value.map(r => r.id)).toEqual([1]);

    sw.query.value = "o/beta";
    expect(sw.otherRows.value.map(r => r.id)).toEqual([3]);
  });

  it("toggleStar flips optimistically, writes via ProjectStarsApi.add, and adds to starRows", async () => {
    search([{ id: 5, name: "X", fullPath: "o/X", starred: false }]);
    const sw = useProjectSwitcher();
    await sw.load();

    const row = sw.otherRows.value[0]!;
    await sw.toggleStar(row);

    expect(api.addStar).toHaveBeenCalledWith({ projectId: 5 });
    expect(sw.starRows.value.map(r => r.id)).toContain(5);
  });

  it("togglePin delegates to pins.togglePin in lite form", async () => {
    const sw = useProjectSwitcher();
    await sw.togglePin({ id: 9, name: "Z", fullPath: "o/Z", starred: false, pinned: false, archived: false });

    expect(pins.togglePin).toHaveBeenCalledWith({ id: 9, fullPath: "o/Z", name: "Z" });
  });
});
