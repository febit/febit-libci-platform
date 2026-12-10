/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { describe, expect, it } from "vitest";
import {
  applyJobState,
  applyPipelineState,
  applyStageState,
  attemptToJobState,
  createPipelineStateCache,
  mergeJobAttemptState,
  snapshotOfCache,
} from "./realtime-state";

function makeCache() {
  return createPipelineStateCache(10);
}

describe("merge revision 合并", () => {
  it("无旧节点时接受任意 revision", () => {
    const cache = makeCache();
    applyPipelineState(cache, 5, { pipelineId: 10, status: "running", revision: 5 });
    expect(cache.pipeline).toEqual({ revision: 5, state: expect.objectContaining({ status: "running" }) });
  });

  it("revision 更大时更新节点", () => {
    const cache = makeCache();
    applyPipelineState(cache, 5, { pipelineId: 10, status: "running", revision: 5 });
    applyPipelineState(cache, 7, { pipelineId: 10, status: "success", revision: 7 });
    expect(cache.pipeline?.state.status).toBe("success");
    expect(cache.pipeline?.revision).toBe(7);
  });

  it("revision 相等或更小时丢弃（重复/乱序）", () => {
    const cache = makeCache();
    applyPipelineState(cache, 5, { pipelineId: 10, status: "running", revision: 5 });
    applyPipelineState(cache, 5, { pipelineId: 10, status: "success", revision: 5 });
    applyPipelineState(cache, 3, { pipelineId: 10, status: "failed", revision: 3 });
    expect(cache.pipeline?.state.status).toBe("running");
  });

  it("stage/job 按 iid 独立合并", () => {
    const cache = makeCache();
    applyStageState(cache, 1, 5, { iid: 1, status: "running", revision: 5 });
    applyStageState(cache, 1, 3, { iid: 1, status: "failed", revision: 3 });
    expect(cache.stages.get(1)?.state.status).toBe("running");

    applyJobState(cache, 1, 8, { iid: 1, status: "running", revision: 8 });
    applyJobState(cache, 1, 9, { iid: 1, status: "success", revision: 9 });
    expect(cache.jobs.get(1)?.state.status).toBe("success");
    expect(cache.jobs.get(1)?.revision).toBe(9);
  });
});

describe("attemptToJobState", () => {
  it("jobAttemptLiteVO → JobStateVO：statusRevision 映射为 revision，不含 stageIid", () => {
    const vo = attemptToJobState({
      id: "a1",
      pipelineId: 1,
      jobIid: 3,
      jobId: 9,
      jobPlanId: 5,
      attempt: 2,
      latest: true,
      failureAllowed: false,
      status: "running",
      statusRevision: 12,
      runnerId: 7,
      startedAt: "2026-01-01T00:00:00Z",
      completedAt: "2026-01-01T00:01:00Z",
      exitCode: 1,
      failureReason: "boom",
    });

    expect(vo).toEqual({
      pipelineId: 1,
      iid: 3,
      attempt: 2,
      status: "running",
      revision: 12,
      runnerId: 7,
      startedAt: "2026-01-01T00:00:00Z",
      completedAt: "2026-01-01T00:01:00Z",
      exitCode: 1,
      failureReason: "boom",
    });
    expect(vo.stageIid).toBeUndefined();
  });

  it("可选字段缺失时保持 undefined", () => {
    const vo = attemptToJobState({ pipelineId: 1, jobIid: 1, attempt: 1, status: "success" });
    expect(vo.runnerId).toBeUndefined();
    expect(vo.exitCode).toBeUndefined();
    expect(vo.failureReason).toBeUndefined();
    expect(vo.startedAt).toBeUndefined();
    expect(vo.completedAt).toBeUndefined();
    expect(vo.revision).toBeUndefined();
  });

  it("jobIid 缺失时 iid 保持 undefined", () => {
    const vo = attemptToJobState({ pipelineId: 1, attempt: 1, status: "running", statusRevision: 3 });
    expect(vo.iid).toBeUndefined();
  });
});

describe("mergeJobAttemptState", () => {
  it("合并进 job 节点，无旧节点时接受", () => {
    const cache = makeCache();
    mergeJobAttemptState(cache, { pipelineId: 10, jobIid: 1, attempt: 2, status: "running", statusRevision: 7 });
    expect(cache.jobs.get(1)?.state).toMatchObject({ iid: 1, attempt: 2, status: "running", revision: 7 });
  });

  it("沿用缓存中已有 stageIid（JobAttemptLiteVO 无此字段）", () => {
    const cache = makeCache();
    applyJobState(cache, 1, 5, { iid: 1, stageIid: 3, attempt: 1, status: "running", revision: 5 });
    mergeJobAttemptState(cache, { pipelineId: 10, jobIid: 1, attempt: 2, status: "success", statusRevision: 9 });
    expect(cache.jobs.get(1)?.state).toMatchObject({ stageIid: 3, attempt: 2, status: "success", revision: 9 });
  });

  it("低 revision 丢弃", () => {
    const cache = makeCache();
    applyJobState(cache, 1, 10, { iid: 1, stageIid: 1, attempt: 1, status: "success", revision: 10 });
    mergeJobAttemptState(cache, { pipelineId: 10, jobIid: 1, attempt: 1, status: "running", statusRevision: 8 });
    expect(cache.jobs.get(1)?.state.status).toBe("success");
  });

  it("缺 statusRevision 时丢弃", () => {
    const cache = makeCache();
    mergeJobAttemptState(cache, { pipelineId: 10, jobIid: 1, attempt: 1, status: "running" });
    expect(cache.jobs.size).toBe(0);
  });
});

describe("snapshotOfCache", () => {
  it("按 iid 排序输出 stage/job 列表", () => {
    const cache = makeCache();
    applyStageState(cache, 2, 1, { iid: 2, status: "success" });
    applyStageState(cache, 1, 1, { iid: 1, status: "running" });
    applyJobState(cache, 2, 1, { iid: 2, status: "running" });
    applyJobState(cache, 1, 1, { iid: 1, status: "success" });

    const snap = snapshotOfCache(cache);
    expect(snap.stages.map(s => s.iid)).toEqual([1, 2]);
    expect(snap.jobs.map(j => j.iid)).toEqual([1, 2]);
  });

  it("无数据时输出空列表", () => {
    const snap = snapshotOfCache(makeCache());
    expect(snap.pipeline).toBeUndefined();
    expect(snap.stages).toEqual([]);
    expect(snap.jobs).toEqual([]);
  });
});
