/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { JobAttemptLiteVO, JobStateVO, PipelineStateVO, StageStateVO } from "@/api/schema";

/** Wire aliases between the lite attempt VO and the realtime job state; both directions must use this one map. */
export const JOB_ATTEMPT_FIELD_ALIASES = {
  iid: "jobIid",
  revision: "statusRevision",
} as const;

export interface StateNode<T> {
  revision: number;
  state: T;
}

export interface PipelineStateCache {
  pipelineId: number;
  pipeline?: StateNode<PipelineStateVO>;
  stages: Map<number, StateNode<StageStateVO>>;
  jobs: Map<number, StateNode<JobStateVO>>;
}

export interface PipelineStateSnapshot {
  pipelineId: number;
  pipeline?: PipelineStateVO;
  stages: StageStateVO[];
  jobs: JobStateVO[];
}

export function createPipelineStateCache(pipelineId: number): PipelineStateCache {
  return {
    pipelineId,
    stages: new Map(),
    jobs: new Map(),
  };
}

/** Returns `undefined` for out-of-order or duplicate events: only a newer revision may be committed. */
function mergeStateNode<T>(cur: StateNode<T> | undefined, revision: number, state: T): StateNode<T> | undefined {
  if (cur != null && revision <= cur.revision) {
    return undefined;
  }
  return { revision, state };
}

export function applyPipelineState(cache: PipelineStateCache, revision: number, state: PipelineStateVO): void {
  const merged = mergeStateNode(cache.pipeline, revision, state);
  if (merged) {
    cache.pipeline = merged;
  }
}

export function applyStageState(cache: PipelineStateCache, iid: number, revision: number, state: StageStateVO): void {
  const merged = mergeStateNode(cache.stages.get(iid), revision, state);
  if (merged) {
    cache.stages.set(iid, merged);
  }
}

export function applyJobState(cache: PipelineStateCache, iid: number, revision: number, state: JobStateVO): void {
  const merged = mergeStateNode(cache.jobs.get(iid), revision, state);
  if (merged) {
    cache.jobs.set(iid, merged);
  }
}

/** A lite attempt carries no stageIid, so this must not be used where stageIid is required. */
export function attemptToJobState(attempt: JobAttemptLiteVO): JobStateVO {
  return {
    pipelineId: attempt.pipelineId,
    iid: attempt[JOB_ATTEMPT_FIELD_ALIASES.iid],
    attempt: attempt.attempt,
    status: attempt.status,
    runnerId: attempt.runnerId,
    startedAt: attempt.startedAt,
    completedAt: attempt.completedAt,
    exitCode: attempt.exitCode,
    failureReason: attempt.failureReason,
    revision: attempt[JOB_ATTEMPT_FIELD_ALIASES.revision],
  };
}

/** The existing stageIid is kept here, or a lite attempt would erase it. */
export function mergeJobAttemptState(cache: PipelineStateCache, attempt: JobAttemptLiteVO): void {
  const iid = attempt[JOB_ATTEMPT_FIELD_ALIASES.iid];
  const revision = attempt[JOB_ATTEMPT_FIELD_ALIASES.revision];
  if (iid == null || typeof revision !== "number") {
    return;
  }
  const vo = attemptToJobState(attempt);
  const prev = cache.jobs.get(iid);
  if (prev?.state.stageIid != null && vo.stageIid == null) {
    vo.stageIid = prev.state.stageIid;
  }
  applyJobState(cache, iid, revision, vo);
}

function sortedByIid<T extends { iid?: number }>(nodes: Iterable<StateNode<T>>): T[] {
  return [...nodes].map(n => n.state).sort((a, b) => (a.iid ?? 0) - (b.iid ?? 0));
}

export function snapshotOfCache(cache: PipelineStateCache): PipelineStateSnapshot {
  return {
    pipelineId: cache.pipelineId,
    pipeline: cache.pipeline?.state,
    stages: sortedByIid(cache.stages.values()),
    jobs: sortedByIid(cache.jobs.values()),
  };
}
