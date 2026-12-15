/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { AttemptState } from "./pipeline";
import {
  cursorRange,
  isJobAttemptCancelable,
  isJobAttemptDurationLive,
  isJobAttemptLive,
  isJobAttemptPending,
  isJobAttemptRetryable,
  isJobAttemptTerminal,
  isJobWaitManualConfirm,
  isPipelineActive,
  isPipelineRetryable,
  isPipelineTerminal,
  JOB_ATTEMPT_CANCELABLE_STATUSES,
  JOB_ATTEMPT_DURATION_LIVE_STATUSES,
  JOB_ATTEMPT_LIVE_STATUSES,
  JOB_ATTEMPT_PENDING_STATUSES,
  JOB_ATTEMPT_RETRYABLE_STATUSES,
  JOB_ATTEMPT_TERMINAL_STATUSES,
  jobAttemptDurationText,
  jobRag,
  manualWaitingOf,
  mergeJobRows,
  mergeJobSnapshot,
  mergeLiveAttempt,
  mergePipelineSnapshot,
  PIPELINE_ACTIVE_STATUSES,
  PIPELINE_RETRYABLE_STATUSES,
  PIPELINE_TERMINAL_STATUSES,
  pipelineDurationText,
  pipelineRag,
  resolveFollowedLogAttempt,
  stageRag,
} from "./pipeline";
import type { PipelineStateSnapshot } from "./realtime-state";
import type { JobAttemptStatus, JobVO, PipelineStatus, PipelineVO, StageStatus } from "@/api/schema";
import { describe, expect, it, vi } from "vitest";
import {
  jobStatusAnimClass,
  pipelineCancelDecision,
  pipelineRerunDecision,
  pipelineRerunNotice,
  pipelineTriggeredNotice,
  ragBorder,
} from "@/components/meta/pipeline";
import { STATUS_COLOR_VARS } from "@/shared/utils/statusColors";

const ALL_PIPELINE: PipelineStatus[] = [
  "created",
  "running",
  "retry_resetting",
  "canceling",
  "success",
  "failed",
  "canceled",
];

describe("pipeline-status", () => {
  it("tERMINAL and ACTIVE partition the whole PipelineStatus enum", () => {
    const union = new Set([...PIPELINE_TERMINAL_STATUSES, ...PIPELINE_ACTIVE_STATUSES]);
    expect([...union].sort()).toEqual([...ALL_PIPELINE].sort());
    for (const s of PIPELINE_TERMINAL_STATUSES) {
      expect(PIPELINE_ACTIVE_STATUSES.has(s)).toBe(false);
    }
  });

  it("isPipelineTerminal / isPipelineActive classify correctly", () => {
    expect(isPipelineTerminal("success")).toBe(true);
    expect(isPipelineTerminal("failed")).toBe(true);
    expect(isPipelineTerminal("canceled")).toBe(true);
    expect(isPipelineTerminal("running")).toBe(false);

    expect(isPipelineActive("running")).toBe(true);
    expect(isPipelineActive("created")).toBe(true);
    expect(isPipelineActive("retry_resetting")).toBe(true);
    expect(isPipelineActive("canceling")).toBe(true);
    expect(isPipelineActive("success")).toBe(false);
  });

  it("isPipelineRetryable = running | failed | canceled (matches backend PipelineLifecycle.retry)", () => {
    expect([...PIPELINE_RETRYABLE_STATUSES].sort()).toEqual(["canceled", "failed", "running"]);
    expect(isPipelineRetryable("failed")).toBe(true);
    expect(isPipelineRetryable("retry_resetting")).toBe(false);
    expect(isPipelineRetryable("success")).toBe(false);
    expect(isPipelineRetryable(null)).toBe(false);
  });

  it("null / undefined status is neither terminal nor active", () => {
    expect(isPipelineTerminal(null)).toBe(false);
    expect(isPipelineTerminal(undefined)).toBe(false);
    expect(isPipelineActive(null)).toBe(false);
    expect(isPipelineActive(undefined)).toBe(false);
  });

  describe("cancel / rerun decisions", () => {
    it("permission denial takes priority over lifecycle", () => {
      expect(pipelineCancelDecision("running", "需要更高权限")).toBe("需要更高权限");
      expect(pipelineRerunDecision("failed", "需要更高权限")).toBe("需要更高权限");
    });

    it("lifecycle unmet -> returns reason text", () => {
      expect(pipelineCancelDecision("success", true)).toBe("当前状态不可取消");
      expect(pipelineCancelDecision("canceled", true)).toBe("当前状态不可取消");
      expect(pipelineRerunDecision("running", true)).toBe("仅成功、失败或已取消的流水线可重跑");
    });

    it("conditions met -> true", () => {
      expect(pipelineCancelDecision("running", true)).toBe(true);
      expect(pipelineCancelDecision("created", true)).toBe(true);
      expect(pipelineCancelDecision("retry_resetting", true)).toBe(true);
      expect(pipelineCancelDecision("canceling", true)).toBe(true);
      expect(pipelineRerunDecision("success", true)).toBe(true);
      expect(pipelineRerunDecision("failed", true)).toBe(true);
      expect(pipelineRerunDecision("canceled", true)).toBe(true);
    });
  });
});

const ALL_JOB: JobAttemptStatus[] = [
  "created",
  "manual",
  "pending",
  "preparing",
  "scheduled",
  "delayed",
  "running",
  "canceling",
  "skipped",
  "canceled",
  "failed",
  "success",
];

describe("jobAttemptStatus partition invariants", () => {
  it("terminal / live / pending cover all 12 statuses without overlap", () => {
    const union = new Set([
      ...JOB_ATTEMPT_TERMINAL_STATUSES,
      ...JOB_ATTEMPT_LIVE_STATUSES,
      ...JOB_ATTEMPT_PENDING_STATUSES,
    ]);
    expect([...union].sort()).toEqual([...ALL_JOB].sort());
    const terminalLive = [...JOB_ATTEMPT_TERMINAL_STATUSES].filter(s => JOB_ATTEMPT_LIVE_STATUSES.has(s));
    const terminalPending = [...JOB_ATTEMPT_TERMINAL_STATUSES].filter(s => JOB_ATTEMPT_PENDING_STATUSES.has(s));
    const livePending = [...JOB_ATTEMPT_LIVE_STATUSES].filter(s => JOB_ATTEMPT_PENDING_STATUSES.has(s));
    expect(terminalLive).toEqual([]);
    expect(terminalPending).toEqual([]);
    expect(livePending).toEqual([]);
  });
});

describe("job-status predicates", () => {
  it("isJobAttemptTerminal", () => {
    expect(isJobAttemptTerminal("success")).toBe(true);
    expect(isJobAttemptTerminal("canceling")).toBe(false);
  });

  it("isJobAttemptLive", () => {
    expect(isJobAttemptLive("running")).toBe(true);
    expect(isJobAttemptLive("created")).toBe(false);
  });

  it("isJobAttemptPending", () => {
    expect(isJobAttemptPending("manual")).toBe(true);
    expect(isJobAttemptPending("running")).toBe(false);
  });

  it("isJobAttemptRetryable = failed | canceled", () => {
    expect([...JOB_ATTEMPT_RETRYABLE_STATUSES].sort()).toEqual(["canceled", "failed"]);
    expect(isJobAttemptRetryable("failed")).toBe(true);
    expect(isJobAttemptRetryable("running")).toBe(false);
  });

  it("isJobAttemptCancelable covers not-started and in-progress (matches backend isCancelable)", () => {
    expect([...JOB_ATTEMPT_CANCELABLE_STATUSES].sort()).toEqual([
      "created",
      "delayed",
      "manual",
      "pending",
      "preparing",
      "running",
      "scheduled",
    ]);
    expect(isJobAttemptCancelable("pending")).toBe(true);
    expect(isJobAttemptCancelable("manual")).toBe(true);
    expect(isJobAttemptCancelable("success")).toBe(false);
    expect(isJobAttemptCancelable("canceling")).toBe(false);
  });

  it("isJobAttemptDurationLive = running | manual | canceling", () => {
    expect([...JOB_ATTEMPT_DURATION_LIVE_STATUSES].sort()).toEqual(["canceling", "manual", "running"]);
    expect(isJobAttemptDurationLive("manual")).toBe(true);
    expect(isJobAttemptDurationLive("created")).toBe(false);
  });

  it("isJobWaitManualConfirm: only unconfirmed manual blocks", () => {
    expect(isJobWaitManualConfirm({ status: "manual" })).toBe(true);
    expect(isJobWaitManualConfirm({ status: "manual", manualConfirmedAt: "2026-01-01T00:00:00Z" })).toBe(false);
    expect(isJobWaitManualConfirm({ status: "scheduled" })).toBe(false);
    expect(isJobWaitManualConfirm(null)).toBe(false);
    expect(isJobWaitManualConfirm(undefined)).toBe(false);
  });
});

describe("manualWaitingOf", () => {
  it("counts only unconfirmed manual jobs", () => {
    expect(manualWaitingOf(null)).toEqual({ count: 0 });
    expect(manualWaitingOf([])).toEqual({ count: 0 });
    expect(
      manualWaitingOf([
        { latestAttempt: { status: "manual" }, iid: 1 },
        { latestAttempt: { status: "manual", manualConfirmedAt: "2026-01-01T00:00:00Z" }, iid: 2 },
        { latestAttempt: { status: "running" }, iid: 3 },
        {},
      ]),
    ).toEqual({ count: 1, firstIid: 1 });
  });

  it("first waiting job uses earliest match, skips missing iid", () => {
    expect(
      manualWaitingOf([{ latestAttempt: { status: "manual" } }, { latestAttempt: { status: "manual" }, iid: 7 }]),
    ).toEqual({ count: 2, firstIid: 7 });
  });
});

const NOW = 1_700_000_000_000;

describe("pipelineDurationText", () => {
  it("running: now - startedAt", () => {
    expect(pipelineDurationText({ status: "running", startedAt: new Date(NOW - 5000).toISOString() }, NOW)).toBe("5s");
  });

  it("running (created is active too): falls back to createdAt", () => {
    expect(pipelineDurationText({ status: "created", createdAt: new Date(NOW - 65_000).toISOString() }, NOW)).toBe(
      "1m5s",
    );
  });

  it("running with no startedAt or createdAt: dash", () => {
    expect(pipelineDurationText({ status: "running" }, NOW)).toBe("—");
  });

  it("terminal: completedAt - startedAt", () => {
    expect(
      pipelineDurationText(
        {
          status: "success",
          startedAt: new Date(NOW - 65_000).toISOString(),
          completedAt: new Date(NOW).toISOString(),
        },
        NOW,
      ),
    ).toBe("1m5s");
  });

  it("terminal with no completedAt: dash", () => {
    expect(pipelineDurationText({ status: "success", startedAt: new Date(NOW - 5000).toISOString() }, NOW)).toBe("—");
  });

  it("end before start (bad data): clamped to dash", () => {
    expect(
      pipelineDurationText(
        {
          status: "failed",
          startedAt: new Date(NOW).toISOString(),
          completedAt: new Date(NOW - 10_000).toISOString(),
        },
        NOW,
      ),
    ).toBe("—");
  });

  it("default now uses Date.now(), returns non-empty string", () => {
    expect(
      typeof pipelineDurationText({ status: "running", startedAt: new Date(Date.now() - 1000).toISOString() }),
    ).toBe("string");
  });
});

describe("jobAttemptDurationText", () => {
  it("running (no completedAt): now - startedAt", () => {
    expect(jobAttemptDurationText({ status: "running", startedAt: new Date(NOW - 5000).toISOString() }, NOW)).toBe(
      "5s",
    );
  });

  it("manual is duration-live too: now - startedAt", () => {
    expect(jobAttemptDurationText({ status: "manual", startedAt: new Date(NOW - 65_000).toISOString() }, NOW)).toBe(
      "1m5s",
    );
  });

  it("running with no startedAt: dash", () => {
    expect(jobAttemptDurationText({ status: "running" }, NOW)).toBe("—");
  });

  it("running with no status: dash", () => {
    expect(jobAttemptDurationText({ startedAt: new Date(NOW - 5000).toISOString() }, NOW)).toBe("—");
  });

  it("non duration-live with no completedAt (e.g. canceled): dash", () => {
    expect(jobAttemptDurationText({ status: "canceled", startedAt: new Date(NOW - 5000).toISOString() }, NOW)).toBe(
      "—",
    );
  });

  it("terminal (failed, has completedAt): completedAt - startedAt", () => {
    expect(
      jobAttemptDurationText(
        {
          status: "failed",
          startedAt: new Date(NOW - 65_000).toISOString(),
          completedAt: new Date(NOW).toISOString(),
        },
        NOW,
      ),
    ).toBe("1m5s");
  });

  it("terminal with no completedAt: dash", () => {
    expect(jobAttemptDurationText({ status: "success", startedAt: new Date(NOW - 5000).toISOString() }, NOW)).toBe("—");
  });

  it("start after end (bad data): clamped to dash", () => {
    expect(
      jobAttemptDurationText(
        {
          status: "success",
          startedAt: new Date(NOW).toISOString(),
          completedAt: new Date(NOW - 10_000).toISOString(),
        },
        NOW,
      ),
    ).toBe("—");
  });
});

function pipelineRow(over: Partial<PipelineVO> = {}): PipelineVO {
  return {
    id: 1,
    iid: 3,
    status: "created",
    stageStates: [
      { iid: 1, status: "waiting" as StageStatus, revision: 3 },
      { iid: 2, status: "waiting" as StageStatus, revision: 3 },
    ],
    ...over,
  } as PipelineVO;
}

describe("mergePipelineSnapshot", () => {
  it("no snapshot -> returns row unchanged", () => {
    const row = pipelineRow();
    expect(mergePipelineSnapshot(row, undefined)).toBe(row);
  });

  it("merges pipeline state (status / startedAt / completedAt / statusRevision)", () => {
    const snapshot: PipelineStateSnapshot = {
      pipelineId: 1,
      pipeline: { pipelineId: 1, status: "running", revision: 12, startedAt: "2026-01-01T00:00:00Z" },
      stages: [],
      jobs: [],
    };
    const merged = mergePipelineSnapshot(pipelineRow(), snapshot);
    expect(merged.status).toBe("running");
    expect(merged.startedAt).toBe("2026-01-01T00:00:00Z");
    expect(merged.statusRevision).toBe(12);
    expect(merged.iid).toBe(3);
  });

  it("merges stage state: overrides by iid, appends extra live stages, keeps initial when none", () => {
    const snapshot: PipelineStateSnapshot = {
      pipelineId: 1,
      pipeline: undefined,
      stages: [
        { iid: 1, status: "success" as StageStatus, revision: 5 },
        { iid: 2, status: "running" as StageStatus, revision: 7, startedAt: "2026-01-01T00:00:10Z" },
        { iid: 3, status: "waiting" as StageStatus, revision: 1 },
      ],
      jobs: [],
    };
    const merged = mergePipelineSnapshot(pipelineRow(), snapshot);
    expect(merged.stageStates).toEqual([
      { iid: 1, status: "success", revision: 5 },
      { iid: 2, status: "running", revision: 7, startedAt: "2026-01-01T00:00:10Z" },
      { iid: 3, status: "waiting", revision: 1 },
    ]);

    const kept = mergePipelineSnapshot(pipelineRow(), { pipelineId: 1, pipeline: undefined, stages: [], jobs: [] });
    expect(kept.stageStates).toEqual(pipelineRow().stageStates);
  });

  it("unchanged pipeline and stages -> reuses row reference", () => {
    const snapshot: PipelineStateSnapshot = {
      pipelineId: 1,
      pipeline: { pipelineId: 1, status: "running", revision: 12, startedAt: "2026-01-01T00:00:00Z" },
      stages: [{ iid: 1, status: "success" as StageStatus, revision: 5 }],
      jobs: [],
    };
    const row = pipelineRow({
      status: "running",
      statusRevision: 12,
      startedAt: "2026-01-01T00:00:00Z",
      stageStates: [{ iid: 1, status: "success" as StageStatus, revision: 5 }],
    });
    expect(mergePipelineSnapshot(row, snapshot)).toBe(row);
  });
});

function jobRow(over: Partial<JobVO> = {}): JobVO {
  return {
    id: 10,
    iid: 5,
    latestAttempt: { jobIid: 5, attempt: 1, status: "created" },
    ...over,
  } as JobVO;
}

describe("cursorRange", () => {
  it("returns max/min id regardless of row order", () => {
    expect(cursorRange([{ id: 5 }, { id: 1 }, { id: 9 }], r => r.id)).toEqual({ largest: 9, smallest: 1 });
  });

  it("skips missing values", () => {
    expect(cursorRange([{ id: null }, { id: 3 }, {}], r => r.id)).toEqual({ largest: 3, smallest: 3 });
  });

  it("empty list returns empty bounds", () => {
    expect(cursorRange([] as Array<{ id?: number }>, r => r.id)).toEqual({});
  });
});

describe("mergeJobSnapshot", () => {
  it("no snapshot -> returns row unchanged", () => {
    const row = jobRow();
    expect(mergeJobSnapshot(row, undefined)).toBe(row);
  });

  it("merges live job state by iid into latestAttempt, keeps other fields", () => {
    const snapshot: PipelineStateSnapshot = {
      pipelineId: 1,
      pipeline: undefined,
      stages: [],
      jobs: [{ iid: 5, status: "running", revision: 9, startedAt: "2026-01-01T00:00:05Z" }],
    };
    const merged = mergeJobSnapshot(jobRow(), snapshot);
    expect(merged.latestAttempt?.status).toBe("running");
    expect(merged.latestAttempt?.statusRevision).toBe(9);
    expect(merged.latestAttempt?.startedAt).toBe("2026-01-01T00:00:05Z");
    expect(merged.latestAttempt?.attempt).toBe(1);
    expect(merged.id).toBe(10);
  });

  it("no matching iid -> returns row unchanged", () => {
    const snapshot: PipelineStateSnapshot = {
      pipelineId: 1,
      pipeline: undefined,
      stages: [],
      jobs: [{ iid: 99, status: "success", revision: 1 }],
    };
    const row = jobRow();
    expect(mergeJobSnapshot(row, snapshot)).toBe(row);
  });

  it("missing status in job event -> keeps existing status", () => {
    const snapshot: PipelineStateSnapshot = {
      pipelineId: 1,
      pipeline: undefined,
      stages: [],
      jobs: [{ iid: 5, revision: 9, startedAt: "2026-01-01T00:00:05Z" }],
    };
    const merged = mergeJobSnapshot(jobRow(), snapshot);
    expect(merged.latestAttempt?.status).toBe("created");
    expect(merged.latestAttempt?.startedAt).toBe("2026-01-01T00:00:05Z");
  });

  it("attempt change clears prior failure reason / exit code / completedAt", () => {
    const snapshot: PipelineStateSnapshot = {
      pipelineId: 1,
      pipeline: undefined,
      stages: [],
      jobs: [{ iid: 5, attempt: 2, status: "running", revision: 10 }],
    };
    const row = jobRow({
      latestAttempt: {
        jobIid: 5,
        attempt: 1,
        status: "failed",
        statusRevision: 9,
        failureReason: "script failed",
        exitCode: 1,
        completedAt: "2026-01-01T00:00:10Z",
      },
    });
    const merged = mergeJobSnapshot(row, snapshot);
    expect(merged.latestAttempt?.attempt).toBe(2);
    expect(merged.latestAttempt?.status).toBe("running");
    expect(merged.latestAttempt?.failureReason).toBeNull();
    expect(merged.latestAttempt?.exitCode).toBeNull();
    expect(merged.latestAttempt?.completedAt).toBeNull();
  });

  it("same attempt with missing fields keeps terminal info", () => {
    const snapshot: PipelineStateSnapshot = {
      pipelineId: 1,
      pipeline: undefined,
      stages: [],
      jobs: [{ iid: 5, attempt: 1, status: "running", revision: 10 }],
    };
    const row = jobRow({
      latestAttempt: {
        jobIid: 5,
        attempt: 1,
        status: "failed",
        statusRevision: 9,
        failureReason: "script failed",
        exitCode: 1,
      },
    });
    const merged = mergeJobSnapshot(row, snapshot);
    expect(merged.latestAttempt?.failureReason).toBe("script failed");
    expect(merged.latestAttempt?.exitCode).toBe(1);
  });

  it("up-to-date job revision -> reuses row reference", () => {
    const snapshot: PipelineStateSnapshot = {
      pipelineId: 1,
      pipeline: undefined,
      stages: [],
      jobs: [{ iid: 5, status: "running", revision: 9, startedAt: "2026-01-01T00:00:05Z" }],
    };
    const row = jobRow({ latestAttempt: { jobIid: 5, attempt: 1, status: "running", statusRevision: 9 } });
    expect(mergeJobSnapshot(row, snapshot)).toBe(row);
  });
});

describe("mergeLiveAttempt", () => {
  const attemptRow = (patch: Partial<AttemptState> = {}): AttemptState => ({
    attempt: 1,
    status: "running",
    startedAt: "2026-01-01T00:00:00Z",
    completedAt: null,
    ...patch,
  });

  it("no live attempt -> returns list reference", () => {
    const list = [attemptRow()];
    expect(mergeLiveAttempt(list, null)).toBe(list);
  });

  it("matched attempt uses live state and completedAt", () => {
    const first = attemptRow();
    const list = [first, attemptRow({ attempt: 0, status: "success" })];
    const merged = mergeLiveAttempt(list, attemptRow({ status: "success", completedAt: "2026-01-01T00:01:00Z" }));
    expect(merged[0]?.status).toBe("success");
    expect(merged[0]?.completedAt).toBe("2026-01-01T00:01:00Z");
    // Unmatched entries keep the same reference, so nothing unrelated re-renders.
    expect(merged[1]).toBe(list[1]);
    expect(list[0]?.status).toBe("running");
  });

  it("missing live fields keep list unchanged, reuses array", () => {
    const list = [attemptRow()];
    expect(mergeLiveAttempt(list, { attempt: 1, status: "running" })).toBe(list);
  });

  it("prepends new attempt absent from list", () => {
    const list = [attemptRow()];
    const merged = mergeLiveAttempt(list, attemptRow({ attempt: 2, status: "pending", startedAt: null }));
    expect(merged).toHaveLength(2);
    expect(merged[0]?.attempt).toBe(2);
    expect(merged[0]?.status).toBe("pending");
    expect(list).toHaveLength(1);
  });
});

describe("resolveFollowedLogAttempt", () => {
  it("on log tab, new attempt replaces current", () => {
    expect(resolveFollowedLogAttempt(1, 2, true)).toBe(2);
  });

  it("off log tab: no switch", () => {
    expect(resolveFollowedLogAttempt(1, 2, false)).toBe(1);
  });

  it("older user-selected number is kept", () => {
    expect(resolveFollowedLogAttempt(3, 2, true)).toBe(3);
  });

  it("no live attempt -> keeps current", () => {
    expect(resolveFollowedLogAttempt(1, undefined, true)).toBe(1);
  });
});

describe("pipeline run notifications", () => {
  it("trigger notice has view action opening that run", () => {
    const open = vi.fn();
    const notice = pipelineTriggeredNotice({ id: 7, iid: 12 }, open);

    expect(notice.kind).toBe("success");
    expect(notice.action?.label).toBe("前往查看");
    notice.action?.run();
    expect(open).toHaveBeenCalledWith(7);
  });

  it("rerun notice differs from trigger notice and points to new run", () => {
    const open = vi.fn();
    const notice = pipelineRerunNotice(9, open);

    expect(notice.message).toBe("流水线已重跑");
    notice.action?.run();
    expect(open).toHaveBeenCalledWith(9);
  });

  it("no run id -> no action", () => {
    expect(pipelineTriggeredNotice({ iid: 12 }, vi.fn()).action).toBeUndefined();
    expect(pipelineRerunNotice(undefined, vi.fn()).action).toBeUndefined();
  });
});

function snap(pipelineId: number, jobIid: number, jobRevision: number): PipelineStateSnapshot {
  return {
    pipelineId,
    pipeline: { pipelineId, status: "running", revision: jobRevision, startedAt: "2026-01-01T00:00:00Z" },
    stages: [],
    jobs: [{ iid: jobIid, status: "running", revision: jobRevision }],
  };
}

describe("live event isolation", () => {
  const rowP1 = jobRow({
    pipelineId: 1,
    latestAttempt: { jobIid: 5, attempt: 1, status: "running", statusRevision: 9 },
  });
  const rowP2 = jobRow({
    id: 20,
    iid: 6,
    pipelineId: 2,
    latestAttempt: { jobIid: 6, attempt: 1, status: "running", statusRevision: 9 },
  });

  it("pipeline 1 event does not change pipeline 2 job reference", () => {
    const rows = [rowP1, rowP2];
    const a = mergeJobRows(rows, pid => (pid === 1 ? snap(1, 5, 9) : snap(2, 6, 9)));
    const b = mergeJobRows(rows, pid => (pid === 1 ? snap(1, 5, 10) : snap(2, 6, 9)));
    expect(b[0]).not.toBe(a[0]);
    expect(b[1]).toBe(a[1]);
  });

  it("same-pipeline event for another iid keeps job reference", () => {
    const rows = [rowP1];
    const a = mergeJobRows(rows, () => snap(1, 5, 9));
    const b = mergeJobRows(rows, () => ({ ...snap(1, 5, 9), jobs: [{ iid: 999, status: "running", revision: 10 }] }));
    expect(b[0]).toBe(a[0]);
  });

  it("duplicate live event with unchanged snapshot keeps references", () => {
    const rows = [rowP1, rowP2];
    const a = mergeJobRows(rows, pid => (pid === 1 ? snap(1, 5, 9) : snap(2, 6, 9)));
    const b = mergeJobRows(rows, pid => (pid === 1 ? snap(1, 5, 9) : snap(2, 6, 9)));
    expect(b[0]).toBe(a[0]);
    expect(b[1]).toBe(a[1]);
  });
});

const ragJobs = (...status: JobAttemptStatus[]) => status.map(s => ({ status: s }));

describe("pipelineRag", () => {
  it("terminal mapping: success / failed / canceled", () => {
    expect(pipelineRag("success")).toBe("green");
    expect(pipelineRag("failed")).toBe("red");
    expect(pipelineRag("canceled")).toBe("red");
  });

  it("running -> blue, other active states -> amber", () => {
    expect(pipelineRag("running")).toBe("blue");
    expect(pipelineRag("created")).toBe("amber");
    expect(pipelineRag("canceling")).toBe("amber");
    expect(pipelineRag("retry_resetting")).toBe("amber");
  });

  it("null / unknown status -> grey (default branch)", () => {
    expect(pipelineRag(null)).toBe("grey");
    expect(pipelineRag("weird" as PipelineStatus)).toBe("grey");
    expect(pipelineRag(undefined)).toBe("grey");
  });
});

describe("jobRag", () => {
  it("success green, failed red", () => {
    expect(jobRag("success")).toBe("green");
    expect(jobRag("failed")).toBe("red");
  });

  it("running / preparing -> blue, other active -> amber, terminal -> grey", () => {
    expect(jobRag("running")).toBe("blue");
    expect(jobRag("preparing")).toBe("blue");
    expect(jobRag("manual")).toBe("amber");
    expect(jobRag("canceling")).toBe("amber");
    expect(jobRag("created")).toBe("grey");
    expect(jobRag("skipped")).toBe("grey");
    expect(jobRag("canceled")).toBe("grey");
  });
});

describe("stageRag aggregation", () => {
  it("empty / undefined -> grey", () => {
    expect(stageRag([])).toBe("grey");
    expect(stageRag(undefined)).toBe("grey");
    expect(stageRag(null)).toBe("grey");
  });

  it("any failed -> red overall", () => {
    expect(stageRag(ragJobs("success", "failed"))).toBe("red");
    expect(stageRag(ragJobs("failed"))).toBe("red");
  });

  it("all success -> green; all terminal with non-success -> grey", () => {
    expect(stageRag(ragJobs("success", "success"))).toBe("green");
    expect(stageRag(ragJobs("success", "skipped"))).toBe("grey");
    expect(stageRag(ragJobs("skipped", "canceled"))).toBe("grey");
  });

  it("mixed non-terminal states without failure", () => {
    expect(stageRag(ragJobs("success", "running"))).toBe("blue");
    expect(stageRag(ragJobs("running"))).toBe("blue");
    expect(stageRag(ragJobs("success", "preparing"))).toBe("blue");
    expect(stageRag(ragJobs("created", "pending"))).toBe("amber");
  });
});

describe("ragBorder color contract", () => {
  it("each rag level maps to a shared semantic token", () => {
    expect(ragBorder("red")).toBe(STATUS_COLOR_VARS.danger);
    expect(ragBorder("green")).toBe(STATUS_COLOR_VARS.success);
    expect(ragBorder("amber")).toBe(STATUS_COLOR_VARS.warning);
    expect(ragBorder("blue")).toBe(STATUS_COLOR_VARS.info);
    expect(ragBorder("grey")).toBe(STATUS_COLOR_VARS.neutral);
  });
});

describe("jobStatusAnimClass", () => {
  it.each([
    ["canceling", "libci-status-spin"],
    ["running", "libci-status-breathe"],
    ["manual", "libci-status-pulse"],
  ] as const)("maps %s to %s", (status, expected) => {
    expect(jobStatusAnimClass(status)).toBe(expected);
  });

  it.each([
    "created",
    "pending",
    "preparing",
    "scheduled",
    "delayed",
    "skipped",
    "canceled",
    "failed",
    "success",
  ] as const)("returns empty string for neutral status %s", status => {
    expect(jobStatusAnimClass(status)).toBe("");
  });
});
