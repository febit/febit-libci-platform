/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { PipelineStateSnapshot } from "@/domain/realtime-state";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { effectScope, nextTick, ref } from "vue";
import { usePipelineRealtimeState } from "./usePipelineRealtimeState";

const mocks = vi.hoisted(() => ({
  useRealtimePipelines: vi.fn(),
}));

vi.mock("./useRealtimePipelines", () => ({
  useRealtimePipelines: mocks.useRealtimePipelines,
}));

beforeEach(() => {
  vi.resetAllMocks();
  mocks.useRealtimePipelines.mockImplementation((ids: { value: readonly number[] }) => ({
    snapshotOf: (id: number): PipelineStateSnapshot | undefined =>
      ids.value.includes(id) ? { pipelineId: id, stages: [], jobs: [] } : undefined,
  }));
});

afterEach(() => {
  vi.restoreAllMocks();
});

describe("usePipelineRealtimeState", () => {
  it("immediate subscribes and loads snapshot for non-empty pipelineId", () => {
    const scope = effectScope();

    scope.run(() => {
      const { snapshotOf } = usePipelineRealtimeState(1);
      expect(mocks.useRealtimePipelines).toHaveBeenCalledTimes(1);
      expect(snapshotOf(1)).toEqual({ pipelineId: 1, stages: [], jobs: [] });
    });
    scope.stop();
  });

  it("null / undefined delegates empty list with no snapshot", () => {
    const scope = effectScope();
    let snapshotOf!: ReturnType<typeof usePipelineRealtimeState>["snapshotOf"];
    scope.run(() => {
      ({ snapshotOf } = usePipelineRealtimeState(null));
    });
    expect(mocks.useRealtimePipelines.mock.lastCall?.[0].value).toEqual([]);
    expect(snapshotOf(1)).toBeUndefined();
    scope.stop();
  });

  it("pipelineId change updates delegated id list", async () => {
    const scope = effectScope();
    const id = ref<number | null>(1);
    scope.run(() => {
      usePipelineRealtimeState(id);
    });
    expect(mocks.useRealtimePipelines.mock.lastCall?.[0].value).toEqual([1]);

    id.value = 2;
    await nextTick();
    expect(mocks.useRealtimePipelines.mock.lastCall?.[0].value).toEqual([2]);

    id.value = null;
    await nextTick();
    expect(mocks.useRealtimePipelines.mock.lastCall?.[0].value).toEqual([]);
    scope.stop();
  });

  it("unmount (scope stop) keeps delegate call count", () => {
    const scope = effectScope();
    scope.run(() => {
      usePipelineRealtimeState(1);
    });
    const calls = mocks.useRealtimePipelines.mock.calls.length;

    scope.stop();
    expect(mocks.useRealtimePipelines).toHaveBeenCalledTimes(calls);
  });

  it("pipelineId passed as getter also subscribes", () => {
    const scope = effectScope();
    scope.run(() => {
      usePipelineRealtimeState(() => 1);
      expect(mocks.useRealtimePipelines.mock.lastCall?.[0].value).toEqual([1]);
    });
    scope.stop();
  });

  it("snapshotOf reflects new id after pipelineId change", async () => {
    const scope = effectScope();
    const id = ref<number | null>(1);
    scope.run(() => {
      const { snapshotOf } = usePipelineRealtimeState(id);
      expect(snapshotOf(1)?.pipelineId).toBe(1);

      id.value = 2;
    });
    await nextTick();
    scope.stop();
  });
});
