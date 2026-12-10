/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { JobAttemptStatus, JobVO, PipelineStatus, PipelineVO, StageStateVO } from "@/api/schema";
import type { PipelineStateSnapshot } from "@/domain/realtime-state";
import { JOB_ATTEMPT_FIELD_ALIASES } from "@/domain/realtime-state";
import { elapsedMsSince, formatDuration, toMillis } from "@/shared/utils/time";

interface PipelineStatusFacets {
  terminal: boolean;
  active: boolean;
  retryable: boolean;
  rag: RagLevel;
}

/** Contract: `retryable` mirrors backend `PipelineLifecycle.retry`; a new status must be classified here. */
const PIPELINE_FACETS: Record<PipelineStatus, PipelineStatusFacets> = {
  created: { terminal: false, active: true, retryable: false, rag: "amber" },
  running: { terminal: false, active: true, retryable: true, rag: "blue" },
  retry_resetting: { terminal: false, active: true, retryable: false, rag: "amber" },
  canceling: { terminal: false, active: true, retryable: false, rag: "amber" },
  success: { terminal: true, active: false, retryable: false, rag: "green" },
  failed: { terminal: true, active: false, retryable: true, rag: "red" },
  canceled: { terminal: true, active: false, retryable: true, rag: "red" },
};

function statusesWhere<K extends string, F>(facets: Record<K, F>, predicate: (facet: F) => boolean): ReadonlySet<K> {
  return new Set((Object.keys(facets) as K[]).filter(key => predicate(facets[key])));
}

export const PIPELINE_TERMINAL_STATUSES = statusesWhere(PIPELINE_FACETS, facet => facet.terminal);
export const PIPELINE_ACTIVE_STATUSES = statusesWhere(PIPELINE_FACETS, facet => facet.active);
export const PIPELINE_RETRYABLE_STATUSES = statusesWhere(PIPELINE_FACETS, facet => facet.retryable);

export function isPipelineTerminal(status: PipelineStatus | null | undefined): boolean {
  return status != null && PIPELINE_TERMINAL_STATUSES.has(status);
}

export function isPipelineActive(status: PipelineStatus | null | undefined): boolean {
  return status != null && PIPELINE_ACTIVE_STATUSES.has(status);
}

export function isPipelineRetryable(status: PipelineStatus | null | undefined): boolean {
  return status != null && PIPELINE_RETRYABLE_STATUSES.has(status);
}

interface JobAttemptStatusFacets {
  terminal: boolean;
  live: boolean;
  pending: boolean;
  retryable: boolean;
  cancelable: boolean;
  durationLive: boolean;
  rag: RagLevel;
  animation: "spin" | "breathe" | "pulse" | "none";
}

/** Contract: `cancelable` mirrors backend `JobAttemptStatus.isCancelable()`. */
const JOB_ATTEMPT_FACETS: Record<JobAttemptStatus, JobAttemptStatusFacets> = {
  created: {
    terminal: false,
    live: false,
    pending: true,
    retryable: false,
    cancelable: true,
    durationLive: false,
    rag: "grey",
    animation: "none",
  },
  manual: {
    terminal: false,
    live: false,
    pending: true,
    retryable: false,
    cancelable: true,
    durationLive: true,
    rag: "amber",
    animation: "pulse",
  },
  pending: {
    terminal: false,
    live: false,
    pending: true,
    retryable: false,
    cancelable: true,
    durationLive: false,
    rag: "grey",
    animation: "none",
  },
  preparing: {
    terminal: false,
    live: false,
    pending: true,
    retryable: false,
    cancelable: true,
    durationLive: false,
    rag: "blue",
    animation: "none",
  },
  scheduled: {
    terminal: false,
    live: false,
    pending: true,
    retryable: false,
    cancelable: true,
    durationLive: false,
    rag: "grey",
    animation: "none",
  },
  delayed: {
    terminal: false,
    live: false,
    pending: true,
    retryable: false,
    cancelable: true,
    durationLive: false,
    rag: "grey",
    animation: "none",
  },
  running: {
    terminal: false,
    live: true,
    pending: false,
    retryable: false,
    cancelable: true,
    durationLive: true,
    rag: "blue",
    animation: "breathe",
  },
  canceling: {
    terminal: false,
    live: true,
    pending: false,
    retryable: false,
    cancelable: false,
    durationLive: true,
    rag: "amber",
    animation: "spin",
  },
  skipped: {
    terminal: true,
    live: false,
    pending: false,
    retryable: false,
    cancelable: false,
    durationLive: false,
    rag: "grey",
    animation: "none",
  },
  canceled: {
    terminal: true,
    live: false,
    pending: false,
    retryable: true,
    cancelable: false,
    durationLive: false,
    rag: "grey",
    animation: "none",
  },
  failed: {
    terminal: true,
    live: false,
    pending: false,
    retryable: true,
    cancelable: false,
    durationLive: false,
    rag: "red",
    animation: "none",
  },
  success: {
    terminal: true,
    live: false,
    pending: false,
    retryable: false,
    cancelable: false,
    durationLive: false,
    rag: "green",
    animation: "none",
  },
};

export const JOB_ATTEMPT_TERMINAL_STATUSES = statusesWhere(JOB_ATTEMPT_FACETS, facet => facet.terminal);
export const JOB_ATTEMPT_LIVE_STATUSES = statusesWhere(JOB_ATTEMPT_FACETS, facet => facet.live);
export const JOB_ATTEMPT_PENDING_STATUSES = statusesWhere(JOB_ATTEMPT_FACETS, facet => facet.pending);
export const JOB_ATTEMPT_RETRYABLE_STATUSES = statusesWhere(JOB_ATTEMPT_FACETS, facet => facet.retryable);
export const JOB_ATTEMPT_CANCELABLE_STATUSES = statusesWhere(JOB_ATTEMPT_FACETS, facet => facet.cancelable);
export const JOB_ATTEMPT_DURATION_LIVE_STATUSES = statusesWhere(JOB_ATTEMPT_FACETS, facet => facet.durationLive);

export function isJobAttemptTerminal(status: JobAttemptStatus): boolean {
  return JOB_ATTEMPT_TERMINAL_STATUSES.has(status);
}

export function isJobAttemptLive(status: JobAttemptStatus): boolean {
  return JOB_ATTEMPT_LIVE_STATUSES.has(status);
}

export function isJobAttemptPending(status: JobAttemptStatus): boolean {
  return JOB_ATTEMPT_PENDING_STATUSES.has(status);
}

export function isJobAttemptRetryable(status: JobAttemptStatus): boolean {
  return JOB_ATTEMPT_RETRYABLE_STATUSES.has(status);
}

export function isJobAttemptCancelable(status: JobAttemptStatus): boolean {
  return JOB_ATTEMPT_CANCELABLE_STATUSES.has(status);
}

export function isJobAttemptDurationLive(status: JobAttemptStatus): boolean {
  return JOB_ATTEMPT_DURATION_LIVE_STATUSES.has(status);
}

/** The status→animation mapping is a domain fact; the `libci-status-` CSS prefix is applied in the view layer. */
export function jobAttemptAnimOf(status: JobAttemptStatus): "spin" | "breathe" | "pulse" | "none" {
  return JOB_ATTEMPT_FACETS[status]?.animation ?? "none";
}

/** Contract: mirrors backend `JobState.isAwaitingManualConfirm()`; a confirmed attempt is no longer a gate. */
export function isJobWaitManualConfirm(
  attempt: { status?: JobAttemptStatus | null; manualConfirmedAt?: string | null } | null | undefined,
): boolean {
  return attempt?.status === "manual" && attempt.manualConfirmedAt == null;
}

export interface ManualWaiting {
  count: number;
  /** Iid of the first waiting job, so a stage-level indicator can jump straight to its gate. */
  firstIid?: number;
}

/**
 * Waiting gates are an indicator orthogonal to status, never a status of their own: peers in the same stage keep
 * running while these wait.
 */
export function manualWaitingOf(jobs: readonly JobVO[] | null | undefined): ManualWaiting {
  const waiting: ManualWaiting = { count: 0 };
  for (const job of jobs ?? []) {
    if (!isJobWaitManualConfirm(job.latestAttempt)) {
      continue;
    }
    waiting.count++;
    waiting.firstIid ??= job.iid;
  }
  return waiting;
}

export function pipelineDurationText(
  pipeline: Pick<PipelineVO, "status" | "startedAt" | "completedAt" | "createdAt">,
  now: number = Date.now(),
): string {
  const active = isPipelineActive(pipeline.status);
  const start = pipeline.startedAt ?? pipeline.createdAt;
  const end = active ? now : toMillis(pipeline.completedAt);
  const elapsed = elapsedMsSince(start, end);
  return elapsed > 0 ? formatDuration(elapsed) : "—";
}

export function jobAttemptDurationText(
  attempt:
    | { status?: JobAttemptStatus | null; startedAt?: string | null; completedAt?: string | null }
    | null
    | undefined,
  now: number = Date.now(),
): string {
  if (!attempt?.startedAt || !attempt.status) {
    return "—";
  }
  const live = !attempt.completedAt && isJobAttemptDurationLive(attempt.status);
  const end = live ? now : toMillis(attempt.completedAt);
  if (end <= 0) {
    return "—";
  }
  const elapsed = elapsedMsSince(attempt.startedAt, end);
  return elapsed > 0 ? formatDuration(elapsed) : "—";
}

function mergeStageStates(
  base: StageStateVO[] | undefined,
  liveStages: StageStateVO[] | undefined,
): StageStateVO[] | undefined {
  if (!liveStages || liveStages.length === 0) {
    return base;
  }
  const byIid = new Map(liveStages.map(s => [s.iid, s]));
  const baseArr = base ?? [];
  const merged: StageStateVO[] = baseArr.map(s => {
    const liveStage = s.iid != null ? byIid.get(s.iid) : undefined;
    if (!liveStage) {
      return s;
    }
    const nextStage: StageStateVO = {
      ...s,
      status: liveStage.status ?? s.status,
      startedAt: liveStage.startedAt ?? s.startedAt,
      completedAt: liveStage.completedAt ?? s.completedAt,
      revision: liveStage.revision ?? s.revision,
    };
    const unchanged =
      nextStage.status === s.status
      && nextStage.startedAt === s.startedAt
      && nextStage.completedAt === s.completedAt
      && nextStage.revision === s.revision;
    return unchanged ? s : nextStage;
  });
  const baseIids = new Set(baseArr.map(s => s.iid));
  for (const s of liveStages) {
    if (s.iid != null && !baseIids.has(s.iid)) {
      merged.push(s);
    }
  }
  // Reusing the original reference is required, or downstream re-renders on every tick.
  if (merged.length === baseArr.length && merged.every((s, i) => s === baseArr[i])) {
    return base;
  }
  return merged;
}

export function mergePipelineSnapshot<T extends PipelineVO>(row: T, snapshot: PipelineStateSnapshot | undefined): T {
  const live = snapshot?.pipeline;
  const liveStages = snapshot?.stages;
  if (!live && (!liveStages || liveStages.length === 0)) {
    return row;
  }
  const stageStates = mergeStageStates(row.stageStates, liveStages);
  const status = live?.status ?? row.status;
  const startedAt = live?.startedAt ?? row.startedAt;
  const completedAt = live?.completedAt ?? row.completedAt;
  const statusRevision = live?.revision ?? row.statusRevision;
  if (
    status === row.status
    && startedAt === row.startedAt
    && completedAt === row.completedAt
    && statusRevision === row.statusRevision
    && stageStates === row.stageStates
  ) {
    return row;
  }
  return {
    ...row,
    status,
    startedAt,
    completedAt,
    statusRevision,
    stageStates,
  } as T;
}

export function mergeJobSnapshot<T extends JobVO>(row: T, snapshot: PipelineStateSnapshot | undefined): T {
  if (!snapshot) {
    return row;
  }
  const live = snapshot.jobs.find(j => j.iid === row.iid);
  if (!live) {
    return row;
  }
  const attempt = row.latestAttempt as Record<string, unknown> | null | undefined;
  if (live.revision != null && live.revision === attempt?.[JOB_ATTEMPT_FIELD_ALIASES.revision]) {
    return row;
  }
  // A retried job starts a new attempt: terminal fields of the previous one must not leak into it.
  const sameAttempt = live.attempt == null || attempt == null || live.attempt === attempt.attempt;
  const previous = sameAttempt ? attempt : null;
  return {
    ...row,
    latestAttempt: {
      ...attempt,
      pipelineId: live.pipelineId ?? attempt?.pipelineId,
      [JOB_ATTEMPT_FIELD_ALIASES.iid]: live.iid ?? attempt?.[JOB_ATTEMPT_FIELD_ALIASES.iid],
      attempt: live.attempt ?? attempt?.attempt,
      status: live.status ?? attempt?.status,
      [JOB_ATTEMPT_FIELD_ALIASES.revision]: live.revision ?? attempt?.[JOB_ATTEMPT_FIELD_ALIASES.revision],
      runnerId: live.runnerId ?? attempt?.runnerId,
      startedAt: live.startedAt ?? attempt?.startedAt,
      completedAt: live.completedAt ?? previous?.completedAt ?? null,
      exitCode: live.exitCode ?? previous?.exitCode ?? null,
      failureReason: live.failureReason ?? previous?.failureReason ?? null,
    },
  } as T;
}

export function mergeJobRows<T extends JobVO>(
  rows: readonly T[],
  snapshotOf: (pipelineId: number) => PipelineStateSnapshot | undefined,
): T[] {
  const snap = new Map<number, PipelineStateSnapshot | undefined>();
  const snapOf = (pipelineId: number) => {
    if (!snap.has(pipelineId)) {
      snap.set(pipelineId, snapshotOf(pipelineId));
    }
    return snap.get(pipelineId);
  };
  return rows.map(row => {
    if (row.pipelineId == null) {
      return row;
    }
    return mergeJobSnapshot(row, snapOf(row.pipelineId));
  });
}

export interface CursorRange {
  largest?: number;
  smallest?: number;
}

/**
 * Cursor bounds of a loaded list. Computed from the values, never from row positions: the list endpoints do not
 * declare an order, so treating the first/last row as newest/oldest can invert `after` / `before`.
 */
export function cursorRange<T>(rows: readonly T[], pick: (row: T) => number | null | undefined): CursorRange {
  let largest: number | undefined;
  let smallest: number | undefined;
  for (const row of rows) {
    const value = pick(row);
    if (value == null) {
      continue;
    }
    largest = largest == null ? value : Math.max(largest, value);
    smallest = smallest == null ? value : Math.min(smallest, value);
  }
  return { largest, smallest };
}

export interface AttemptState {
  attempt: number;
  status: JobAttemptStatus;
  startedAt?: string | null;
  completedAt?: string | null;
  exitCode?: number | null;
}

/** The input array must be reused when nothing changed, or realtime ticks re-render the list. */
export function mergeLiveAttempt(
  list: readonly AttemptState[],
  live: AttemptState | null | undefined,
): readonly AttemptState[] {
  if (!live) {
    return list;
  }
  const index = list.findIndex(item => item.attempt === live.attempt);
  const current = index < 0 ? undefined : list[index];
  if (!current) {
    return [live, ...list];
  }
  const startedAt = live.startedAt ?? current.startedAt;
  const completedAt = live.completedAt ?? current.completedAt;
  const exitCode = live.exitCode ?? current.exitCode;
  if (
    current.status === live.status
    && current.startedAt === startedAt
    && current.completedAt === completedAt
    && current.exitCode === exitCode
  ) {
    return list;
  }
  const next = list.slice();
  next[index] = { ...current, status: live.status, startedAt, completedAt, exitCode };
  return next;
}

/**
 * Retry / rerun bumps the live attempt. A viewer on the log tab follows the new one; a lower number is history the
 * user picked on purpose, so it is never overridden.
 */
export function resolveFollowedLogAttempt(current: number, liveAttempt: number | undefined, onLogTab: boolean): number {
  if (!onLogTab || liveAttempt == null || liveAttempt <= current) {
    return current;
  }
  return liveAttempt;
}

export type RagLevel = "red" | "amber" | "green" | "grey" | "blue";

export function pipelineRag(status: PipelineStatus | null | undefined): RagLevel {
  return status == null ? "grey" : (PIPELINE_FACETS[status]?.rag ?? "grey");
}

export interface JobStatusSummary {
  status: JobAttemptStatus;
}

export function stageRag(jobs: JobStatusSummary[] | null | undefined): RagLevel {
  const statuses = jobs?.map(job => job.status) ?? [];
  if (statuses.length === 0) {
    return "grey";
  }
  if (statuses.includes("failed")) {
    return "red";
  }
  // Actively executing jobs paint the stage blue; queued/waiting (created, pending, delayed, manual, …) stay amber.
  if (statuses.some(status => status === "running" || status === "preparing")) {
    return "blue";
  }
  const terminalOnly = statuses.every(status => JOB_ATTEMPT_TERMINAL_STATUSES.has(status));
  if (!terminalOnly) {
    return "amber";
  }
  return statuses.every(status => status === "success") ? "green" : "grey";
}

export function jobRag(status: JobAttemptStatus): RagLevel {
  return JOB_ATTEMPT_FACETS[status]?.rag ?? "grey";
}
