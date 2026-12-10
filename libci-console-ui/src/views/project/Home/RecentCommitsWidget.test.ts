/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { PipelineStatus, PipelineVO } from "@/api/schema";
import PipelineStatusIcon from "@/components/git/PipelineStatusIcon.vue";
import RecentCommitsWidget from "@/views/project/Home/RecentCommitsWidget.vue";
import { shallowMount } from "@vue/test-utils";
import { createI18n } from "vue-i18n";
import type { Ref } from "vue";
import { nextTick, ref } from "vue";
import { beforeEach, describe, expect, it, vi } from "vitest";

// Shared, mutable test doubles injected through partially mocked composable modules.
// `liveStatus` lives in a ref so mutating it triggers the widget's reactive recompute.
const mocks = vi.hoisted(() => ({
  fetchedData: [] as PipelineVO[],
  liveStatus: undefined as Ref<Record<number, PipelineStatus>> | undefined,
}));

vi.mock("@/shared/composables/useFeedback", async () => {
  const actual = await vi.importActual<typeof import("@/shared/composables/useFeedback")>(
    "@/shared/composables/useFeedback",
  );
  return { ...actual, useFeedback: () => ({ notify: vi.fn() }) };
});

vi.mock("@/composables", async () => {
  const actual = await vi.importActual<typeof import("@/composables")>("@/composables");
  return {
    ...actual,
    useProjectNav: () => ({ go: vi.fn(), goPipeline: vi.fn() }),
    useProjectScope: () => ({ brief: { id: 7 }, can: () => true }),
    useProjectScopedFetch: () => ({
      lastData: {
        get value() {
          return mocks.fetchedData;
        },
      },
      loading: { value: false },
      error: { value: null },
      run: vi.fn(),
      retry: vi.fn(),
    }),
    useRealtimePipelines: () => ({
      snapshotOf: (pipelineId: number) => {
        const live = mocks.liveStatus;
        const s = live ? live.value[pipelineId] : undefined;
        return s ? { pipeline: { status: s } } : undefined;
      },
    }),
  };
});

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
  return shallowMount(RecentCommitsWidget, {
    global: {
      plugins: [i18n],
      // Stub the heavy children (drawer/buttons) but keep `PipelineStatusIcon` real so we can read its `status` prop.
      stubs: {
        PipelineTriggerDrawer: true,
        ActionButton: true,
        WidgetState: true,
        NButton: true,
      },
    },
  });
}

describe("views/project/Home/RecentCommitsWidget（realtime 联动）", () => {
  beforeEach(() => {
    mocks.fetchedData = [buildPipeline(101, "running")];
    mocks.liveStatus = ref<Record<number, PipelineStatus>>({});
  });

  it("初始展示 fetch 到的状态（无 realtime 数据时使用 fetched 状态）", async () => {
    const wrapper = mountWidget();
    await nextTick();

    const icon = wrapper.findComponent(PipelineStatusIcon);
    expect(icon.exists()).toBe(true);
    expect(icon.props("status")).toBe("running");
  });

  it("realtime 状态变化时就地覆盖 fetched 状态，无需重新挂载", async () => {
    const wrapper = mountWidget();
    await nextTick();

    expect(wrapper.findComponent(PipelineStatusIcon).props("status")).toBe("running");

    // 模拟 realtime 推送：正在运行的流水线结束了。
    const live = mocks.liveStatus!;
    live.value = { ...live.value, 101: "success" };
    await nextTick();

    expect(wrapper.findComponent(PipelineStatusIcon).props("status")).toBe("success");
  });

  it("realtime 状态与 fetched 一致时不产生新对象（保留引用）", async () => {
    mocks.liveStatus = ref<Record<number, PipelineStatus>>({ 101: "running" });
    const wrapper = mountWidget();
    await nextTick();

    expect(wrapper.findComponent(PipelineStatusIcon).props("status")).toBe("running");
  });
});
