/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { PipelineStateSnapshot } from "@/domain/realtime-state";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { effectScope, nextTick, ref } from "vue";
import { useRealtimePipelines } from "./useRealtimePipelines";

const mocks = vi.hoisted(() => ({
  holdPipeline: vi.fn(),
  snapshotOf: vi.fn(),
}));

vi.mock("@/stores/runtimeState", () => ({
  useRuntimeStateStore: () => mocks,
}));

beforeEach(() => {
  vi.clearAllMocks();
});

afterEach(() => {
  vi.restoreAllMocks();
});

describe("useRealtimePipelines", () => {
  it("row set change subscribes new pipelines and unsubscribes gone ones", async () => {
    mocks.holdPipeline.mockReturnValue(() => {});
    const scope = effectScope();
    const ids = ref([1, 2]);

    scope.run(() => {
      useRealtimePipelines(ids);
    });
    await nextTick();
    expect(mocks.holdPipeline).toHaveBeenCalledTimes(2);
    expect(mocks.holdPipeline).toHaveBeenCalledWith(1);
    expect(mocks.holdPipeline).toHaveBeenCalledWith(2);

    ids.value = [2, 3];
    await nextTick();
    expect(mocks.holdPipeline).toHaveBeenCalledTimes(3);
    expect(mocks.holdPipeline).toHaveBeenCalledWith(3);
    scope.stop();
  });

  it("list extracted by caller via PipelineVO.id subscribes correctly", async () => {
    mocks.holdPipeline.mockReturnValue(() => {});
    const scope = effectScope();
    const ids = ref([1, 2]);

    scope.run(() => {
      useRealtimePipelines(ids);
    });
    await nextTick();
    expect(mocks.holdPipeline).toHaveBeenCalledTimes(2);
    expect(mocks.holdPipeline).toHaveBeenCalledWith(1);
    expect(mocks.holdPipeline).toHaveBeenCalledWith(2);
    scope.stop();
  });

  it("dedupes rows: multiple rows for same pipeline subscribe once", async () => {
    mocks.holdPipeline.mockReturnValue(() => {});
    const scope = effectScope();
    const ids = ref([5, 5, 5]);

    scope.run(() => {
      useRealtimePipelines(ids);
    });
    await nextTick();
    expect(mocks.holdPipeline).toHaveBeenCalledTimes(1);
    expect(mocks.holdPipeline).toHaveBeenCalledWith(5);
    scope.stop();
  });

  it("mergePipelineState merges status/startedAt/completedAt/statusRevision", () => {
    const scope = effectScope();
    let api!: ReturnType<typeof useRealtimePipelines>;
    scope.run(() => {
      api = useRealtimePipelines([]);
    });

    const snapshot: PipelineStateSnapshot = {
      pipelineId: 1,
      pipeline: { pipelineId: 1, status: "running", revision: 12, startedAt: "2026-01-01T00:00:00Z" },
      stages: [],
      jobs: [],
    };
    const merged = api.mergePipelineSnapshot(
      { pipelineId: 1, id: 9, iid: 3, status: "created", startedAt: undefined, completedAt: undefined },
      snapshot,
    );
    expect(merged).toMatchObject({ status: "running", statusRevision: 12, startedAt: "2026-01-01T00:00:00Z" });

    expect(api.mergePipelineSnapshot({ pipelineId: 1, status: "created" }, undefined)).toEqual({
      pipelineId: 1,
      status: "created",
    });
    scope.stop();
  });

  it("mergePipelineState merges stage state by iid with extra live stages appended", () => {
    const scope = effectScope();
    let api!: ReturnType<typeof useRealtimePipelines>;
    scope.run(() => {
      api = useRealtimePipelines([]);
    });

    const snapshot: PipelineStateSnapshot = {
      pipelineId: 1,
      pipeline: undefined,
      stages: [
        { iid: 1, status: "success", revision: 5 },
        { iid: 2, status: "running", revision: 7, startedAt: "2026-01-01T00:00:10Z" },
        { iid: 3, status: "waiting", revision: 1 },
      ],
      jobs: [],
    };
    const merged = api.mergePipelineSnapshot(
      {
        pipelineId: 1,
        id: 9,
        stageStates: [
          { iid: 1, status: "waiting", revision: 3 },
          { iid: 2, status: "waiting", revision: 3 },
        ],
      },
      snapshot,
    );
    expect(merged.stageStates).toEqual([
      { iid: 1, status: "success", revision: 5 },
      { iid: 2, status: "running", revision: 7, startedAt: "2026-01-01T00:00:10Z" },
      { iid: 3, status: "waiting", revision: 1 },
    ]);

    // Keep the initial stageStates when there is no live stage data.
    const noStage = api.mergePipelineSnapshot(
      { pipelineId: 1, stageStates: [{ iid: 1, status: "waiting" }] },
      { pipelineId: 1, pipeline: undefined, stages: [], jobs: [] },
    );
    expect(noStage.stageStates).toEqual([{ iid: 1, status: "waiting" }]);
    scope.stop();
  });

  it("mergeJobState merges latestAttempt state by iid", () => {
    const scope = effectScope();
    let api!: ReturnType<typeof useRealtimePipelines>;
    scope.run(() => {
      api = useRealtimePipelines([]);
    });

    const snapshot: PipelineStateSnapshot = {
      pipelineId: 1,
      pipeline: undefined,
      stages: [],
      jobs: [{ pipelineId: 1, iid: 3, stageIid: 2, attempt: 2, status: "failed", revision: 20, exitCode: 1 }],
    };
    const merged = api.mergeJobSnapshot(
      { pipelineId: 1, id: 9, iid: 3, latestAttempt: { attempt: 1, status: "running" } },
      snapshot,
    );
    expect(merged).toMatchObject({
      latestAttempt: { status: "failed", statusRevision: 20, attempt: 2, exitCode: 1 },
    });

    expect(api.mergeJobSnapshot({ pipelineId: 1, iid: 9, latestAttempt: undefined }, snapshot)).toEqual({
      pipelineId: 1,
      iid: 9,
      latestAttempt: undefined,
    });
    expect(api.mergeJobSnapshot({ pipelineId: 1, iid: 3, latestAttempt: undefined }, undefined)).toEqual({
      pipelineId: 1,
      iid: 3,
      latestAttempt: undefined,
    });
    scope.stop();
  });
});
