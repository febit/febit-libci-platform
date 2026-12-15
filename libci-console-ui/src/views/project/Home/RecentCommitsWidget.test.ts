/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { PipelineStatus, PipelineVO } from "@/api/schema";
import PipelineStatusIcon from "@/components/git/PipelineStatusIcon.vue";
import RecentCommitsWidget from "@/views/project/Home/RecentCommitsWidget.vue";
import { mount } from "@vue/test-utils";
import { createI18n } from "vue-i18n";
import { nextTick } from "vue";
import { beforeEach, describe, expect, it, vi } from "vitest";

// Shared, mutable test doubles injected through partially mocked modules.
// `live` is replaced with a reactive object by the runtime-state mock so writes trigger the widget's computed.
const mocks = vi.hoisted(() => ({
  fetchedData: [] as PipelineVO[],
  live: {} as Record<number, PipelineStatus>,
  holds: [] as number[],
  stops: [] as number[],
}));

vi.mock("@/shared/composables/useFeedback", async () => {
  const actual = await vi.importActual<typeof import("@/shared/composables/useFeedback")>(
    "@/shared/composables/useFeedback",
  );
  return { ...actual, useFeedback: () => ({ notify: vi.fn() }) };
});

vi.mock("@/stores/runtimeState", async () => {
  const { reactive } = await import("vue");
  const live = reactive<Record<number, PipelineStatus>>({});
  mocks.live = live;
  const store = {
    snapshotOf: (pipelineId: number) => {
      const status = live[pipelineId];
      return status ? { pipeline: { status } } : undefined;
    },
    holdPipeline: (pipelineId: number) => {
      mocks.holds.push(pipelineId);
      let stopped = false;
      return () => {
        if (stopped) {
          return;
        }
        stopped = true;
        mocks.stops.push(pipelineId);
      };
    },
  };
  return { useRuntimeStateStore: () => store };
});

vi.mock("@/composables/useProjectNav", async importOriginal => ({
  ...(await importOriginal<typeof import("@/composables/useProjectNav")>()),
  useProjectNav: () => ({ go: vi.fn(), goPipeline: vi.fn() }),
}));

vi.mock("@/composables/useProjectScope", async importOriginal => ({
  ...(await importOriginal<typeof import("@/composables/useProjectScope")>()),
  useProjectScope: () => ({ brief: { id: 7 }, can: () => true }),
}));

vi.mock("@/composables/useProjectScopedFetch", async importOriginal => ({
  ...(await importOriginal<typeof import("@/composables/useProjectScopedFetch")>()),
  useProjectScopedFetch: () => ({
    lastData: {
      get value() {
        return mocks.fetchedData;
      },
    },
    loading: { value: false },
    error: { value: undefined },
    run: vi.fn(),
    retry: vi.fn(),
  }),
}));

function buildPipeline(id: number, status: PipelineStatus): PipelineVO {
  return {
    id,
    status,
    plan: {
      commitSha: "abc1234",
      gitRepoId: "repo-1",
      ref: "main",
      commitTitle: "fix: things",
      name: "pipeline",
      gitCommit: {
        shortSha: "abc1234",
        title: "fix: things",
        authorName: "Alice",
        committedAt: "2026-01-01T00:00:00Z",
      },
    },
    triggeredByName: "Alice",
    createdAt: "2026-01-01T00:00:00Z",
  } as unknown as PipelineVO;
}

function mountWidget() {
  const i18n = createI18n({ legacy: false, locale: "en", messages: { en: {} } });
  return mount(RecentCommitsWidget, {
    global: {
      plugins: [i18n],
      // Stub the heavy drawer/action widgets; keep the row and its `PipelineStatusIcon` real.
      stubs: {
        PipelineTriggerDrawer: true,
        ActionButton: true,
        WidgetState: true,
      },
    },
  });
}

describe("views/project/Home/RecentCommitsWidget (realtime sync)", () => {
  beforeEach(() => {
    mocks.fetchedData = [buildPipeline(101, "running")];
    for (const key of Object.keys(mocks.live)) {
      delete mocks.live[Number(key)];
    }
    mocks.holds.length = 0;
    mocks.stops.length = 0;
  });

  it("no live snapshot shows fetch status and holds subscription", async () => {
    const wrapper = mountWidget();
    await nextTick();

    expect(mocks.holds).toEqual([101]);
    const icon = wrapper.findComponent(PipelineStatusIcon);
    expect(icon.exists()).toBe(true);
    expect(icon.props("status")).toBe("running");
    wrapper.unmount();
  });

  it("live snapshot updates status in place, no row rebuild or resubscribe", async () => {
    const wrapper = mountWidget();
    await nextTick();

    const rowEl = wrapper.find(".libci-compact-row").element;
    expect(wrapper.findComponent(PipelineStatusIcon).props("status")).toBe("running");
    expect(mocks.holds).toEqual([101]);

    // 模拟 realtime 推送：正在运行的流水线结束了。
    mocks.live[101] = "success";
    await nextTick();

    expect(wrapper.findComponent(PipelineStatusIcon).props("status")).toBe("success");
    expect(wrapper.find(".libci-compact-row").element).toBe(rowEl);
    expect(mocks.holds).toEqual([101]);
    expect(mocks.stops).toEqual([]);

    wrapper.unmount();
    expect(mocks.stops).toEqual([101]);
  });
});
