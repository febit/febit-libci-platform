/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { Component } from "vue";
import type { HoldoutPipelineVO, ProjectActivityVO, SysAuditAdminVO } from "@/api/schema";
import { flushPromises, mount } from "@vue/test-utils";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { createPinia } from "pinia";
import EnumDisplay from "@/shared/components/enum/EnumDisplay.vue";
import { ENUMS } from "@/components/meta/enums";
import { fromPromise } from "@/shared/source";
import Activities from "@/views/project/Activities/index.vue";
import Audit from "@/views/admin/Audit/index.vue";
import Holdouts from "@/views/admin/Holdouts.vue";

// Shared API mocks: a first pull (after null) still has more, a pull carrying a cursor closes the
// stream. Keyset loading is scroll-controlled: the inline status row triggers `loadMore` only when
// the user scrolls the table body to the end (no mount/busy auto-exhausting the cursor).
const mocks = vi.hoisted(() => ({
  search: vi.fn(),
  page: vi.fn(),
}));

vi.mock("@/api", () => ({
  AdminHoldoutPipelinesApi: { page: mocks.page },
  ProjectActivitiesApi: { search: mocks.search },
  SysAuditsApi: { search: mocks.search },
}));

// Pages call useI18n() via the vue-i18n auto-import, so mock the real package (not just @/shared/i18n).
vi.mock("vue-i18n", async importOriginal => ({
  ...(await importOriginal<typeof import("vue-i18n")>()),
  useI18n: () => ({ t: (key: string) => `T:${key}`, te: () => true }),
  createI18n: () => ({
    global: {
      t: (key: string) => `T:${key}`,
      te: () => true,
      notify: vi.fn(),
      mergeLocaleMessage: vi.fn(),
      setLocaleMessage: vi.fn(),
      getLocaleMessage: vi.fn(() => ({})),
      locale: { value: "zh-CN" },
      fallbackLocale: { value: "zh-CN" },
    },
  }),
}));

// Keep the data layer fully real (useCursorTableSource + LcTableView + LcCursorLoadMore); stub only the
// surrounding chrome so the test exercises the append wiring end-to-end without router/feedback noise.
vi.mock("@/shared/composables/usePageTitle", async importOriginal => {
  const actual = await importOriginal<typeof import("@/shared/composables/usePageTitle")>();
  return { ...actual, usePageTitle: vi.fn() };
});
vi.mock("@/shared/composables/useFeedback", async importOriginal => {
  const actual = await importOriginal<typeof import("@/shared/composables/useFeedback")>();
  return { ...actual, useFeedback: () => ({ message: vi.fn() }) };
});
vi.mock("@/shared/composables/useMutation", async importOriginal => {
  const actual = await importOriginal<typeof import("@/shared/composables/useMutation")>();
  return { ...actual, useMutation: vi.fn(() => ({ run: vi.fn(() => Promise.resolve({ ok: true })) })) };
});

vi.mock("@/stores/project", async () => {
  const { ref } = await import("vue");
  return { useProjectStore: () => ({ projectId: ref(1) }) };
});

function holdoutVo(): HoldoutPipelineVO {
  return {
    pipelineId: 1,
    status: "success",
    stageCount: 1,
    currentStageIid: 1,
    initiatedAt: "2026-01-01T00:00:00Z",
    revision: 1,
  } satisfies HoldoutPipelineVO;
}

function activityVo(): ProjectActivityVO {
  return {
    projectId: 1,
    type: "SETTING_CHANGED",
    action: "UPDATE",
    outcome: "SUCCESS",
    severity: "NORMAL",
    actorType: "USER",
    actorRef: "user:1",
    actorName: "alice",
    objectType: "PROJECT",
    objectId: "10",
    objectLabel: "p1",
    createdAt: "2026-01-01T00:00:00Z",
    data: {},
  } satisfies ProjectActivityVO;
}

function auditVo(): SysAuditAdminVO {
  return {
    id: "00000000-0000-0000-0000-000000000001",
    type: "AUTH_LOGIN_SUCCEEDED",
    action: "CREATE",
    outcome: "SUCCESS",
    severity: "NORMAL",
    actorType: "USER",
    actorRef: "user:1",
    actorName: "alice",
    objectType: "PROJECT",
    objectId: "10",
    objectLabel: "p1",
    createdAt: "2026-01-01T00:00:00Z",
    data: {},
  } satisfies SysAuditAdminVO;
}

function mountPage(page: Parameters<typeof mount>[0]) {
  return mount(page, {
    global: {
      plugins: [createPinia()],
      stubs: { PageHeader: { template: "<div />" } },
    },
  });
}

function assertAppendWiring(
  Component: Component,
  api: ReturnType<typeof vi.fn>,
  cursorOf: (q: Record<string, unknown>) => unknown,
  vo: () => object,
) {
  beforeEach(() => {
    api.mockReset();
    // First pull (no cursor) still has more; a pull carrying a cursor closes the stream.
    api.mockImplementation((q: Record<string, unknown>) =>
      fromPromise(Promise.resolve({ rows: [vo()], nextAfter: cursorOf(q) != null ? null : "x" })),
    );
  });

  it("inline status follows table, keyset cursor advances on scroll", async () => {
    const wrapper = mountPage(Component);
    await flushPromises();

    // Footer is the inline append status, not the page-mode LcCursorPager (prev/next).
    const footer = wrapper.find(".libci-table-view__pager--inline");
    expect(footer.exists()).toBe(true);
    expect(wrapper.html()).toMatch(/cursorLoaded|cursorEnd/);

    // No auto-load: the first render pulls exactly one page.
    expect(api.mock.calls.length).toBe(1);

    // A second pull carries the keyset cursor only after the user scrolls to the end.
    await wrapper.find(".n-data-table-base-table-body").trigger("scroll");
    await flushPromises();
    const calls = api.mock.calls;
    expect(calls.length).toBeGreaterThanOrEqual(2);
    expect(cursorOf(calls[1]![0] as Record<string, unknown>)).not.toBeUndefined();
  });
}

describe("holdouts page (keyset append wiring)", () => {
  assertAppendWiring(Holdouts, mocks.page, q => (q as { after?: unknown }).after, holdoutVo);

  it("status renders lowercase wire value", async () => {
    mocks.page.mockImplementation(() => fromPromise(Promise.resolve({ rows: [holdoutVo()], nextAfter: null })));
    const wrapper = mountPage(Holdouts);
    await flushPromises();
    expect(wrapper.findComponent(EnumDisplay).props("value")).toBe("success");
  });
});

describe("activities page (keyset append wiring)", () => {
  assertAppendWiring(
    Activities,
    mocks.search,
    q => (q as { body?: { beforeId?: unknown } }).body?.beforeId,
    activityVo,
  );

  it("outcome renders by contract", async () => {
    mocks.search.mockImplementation(() => fromPromise(Promise.resolve({ rows: [activityVo()], nextAfter: null })));
    const wrapper = mountPage(Activities);
    await flushPromises();
    expect(wrapper.findAllComponents(EnumDisplay).some(c => c.props("value") === "SUCCESS")).toBe(true);
  });
});

describe("audit page (keyset append wiring)", () => {
  assertAppendWiring(Audit, mocks.search, q => (q as { body?: { beforeId?: unknown } }).body?.beforeId, auditVo);

  it("outcome and SysAuditType render wire values", async () => {
    mocks.search.mockImplementation(() => fromPromise(Promise.resolve({ rows: [auditVo()], nextAfter: null })));
    const wrapper = mountPage(Audit);
    await flushPromises();
    const values = wrapper.findAllComponents(EnumDisplay).map(c => c.props("value"));
    expect(values).toContain("SUCCESS");
    expect(wrapper.find(".libci-audit-verb").text()).toBe(ENUMS.sysAuditType.AUTH_LOGIN_SUCCEEDED.label());
  });
});
