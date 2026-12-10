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

  it("isPipelineRetryable = running | failed | canceled（对齐后端 PipelineLifecycle.retry）", () => {
    expect([...PIPELINE_RETRYABLE_STATUSES].sort()).toEqual(["canceled", "failed", "running"]);
    expect(isPipelineRetryable("failed")).toBe(true);
    expect(isPipelineRetryable("retry_resetting")).toBe(false);
    expect(isPipelineRetryable("success")).toBe(false);
    expect(isPipelineRetryable(null)).toBe(false);
  });

  it("状态缺失（null/undefined）既非终态也非活动态", () => {
    expect(isPipelineTerminal(null)).toBe(false);
    expect(isPipelineTerminal(undefined)).toBe(false);
    expect(isPipelineActive(null)).toBe(false);
    expect(isPipelineActive(undefined)).toBe(false);
  });

  describe("cancel / rerun 决策", () => {
    it("权限拒绝优先于生命周期判定", () => {
      expect(pipelineCancelDecision("running", "需要更高权限")).toBe("需要更高权限");
      expect(pipelineRerunDecision("failed", "需要更高权限")).toBe("需要更高权限");
    });

    it("生命周期不满足 → 返回可操作的原因文案", () => {
      expect(pipelineCancelDecision("success", true)).toBe("当前状态不可取消");
      expect(pipelineCancelDecision("canceled", true)).toBe("当前状态不可取消");
      expect(pipelineRerunDecision("running", true)).toBe("仅成功、失败或已取消的流水线可重跑");
    });

    it("满足条件 → true", () => {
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

describe("jobAttemptStatus 分区不变量", () => {
  it("终态 / 运行态 / 等待态 覆盖全部 12 个状态且无重叠", () => {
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

describe("job-status 谓词", () => {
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

  it("isJobAttemptCancelable 覆盖未开始与进行中（对齐后端 isCancelable）", () => {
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

  it("isJobWaitManualConfirm：仅未确认的 manual 是闸门", () => {
    expect(isJobWaitManualConfirm({ status: "manual" })).toBe(true);
    expect(isJobWaitManualConfirm({ status: "manual", manualConfirmedAt: "2026-01-01T00:00:00Z" })).toBe(false);
    expect(isJobWaitManualConfirm({ status: "scheduled" })).toBe(false);
    expect(isJobWaitManualConfirm(null)).toBe(false);
    expect(isJobWaitManualConfirm(undefined)).toBe(false);
  });
});

describe("manualWaitingOf", () => {
  it("只数未确认的 manual 作业，已确认与其它状态都不计入", () => {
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

  it("首个等待作业取最早命中，其 iid 缺失时继续向后找", () => {
    expect(
      manualWaitingOf([{ latestAttempt: { status: "manual" } }, { latestAttempt: { status: "manual" }, iid: 7 }]),
    ).toEqual({ count: 2, firstIid: 7 });
  });
});

const NOW = 1_700_000_000_000;

describe("pipelineDurationText", () => {
  it("运行中：now - startedAt", () => {
    expect(pipelineDurationText({ status: "running", startedAt: new Date(NOW - 5000).toISOString() }, NOW)).toBe("5s");
  });

  it("运行中（created 亦算活动态）：回退 createdAt", () => {
    expect(pipelineDurationText({ status: "created", createdAt: new Date(NOW - 65_000).toISOString() }, NOW)).toBe(
      "1m5s",
    );
  });

  it("运行中但 startedAt 与 createdAt 均缺失：横线", () => {
    expect(pipelineDurationText({ status: "running" }, NOW)).toBe("—");
  });

  it("终态：completedAt - startedAt", () => {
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

  it("终态但 completedAt 缺失：横线（无法推算结束时刻）", () => {
    expect(pipelineDurationText({ status: "success", startedAt: new Date(NOW - 5000).toISOString() }, NOW)).toBe("—");
  });

  it("终止时刻早于开始时刻（数据异常）：夹为横线", () => {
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

  it("默认 now 取 Date.now()，结果稳定非空（不抛错）", () => {
    expect(
      typeof pipelineDurationText({ status: "running", startedAt: new Date(Date.now() - 1000).toISOString() }),
    ).toBe("string");
  });
});

describe("jobAttemptDurationText", () => {
  it("运行中（running，无 completedAt）：now - startedAt", () => {
    expect(jobAttemptDurationText({ status: "running", startedAt: new Date(NOW - 5000).toISOString() }, NOW)).toBe(
      "5s",
    );
  });

  it("manual 亦属 duration-live：now - startedAt", () => {
    expect(jobAttemptDurationText({ status: "manual", startedAt: new Date(NOW - 65_000).toISOString() }, NOW)).toBe(
      "1m5s",
    );
  });

  it("运行中但 startedAt 缺失：横线", () => {
    expect(jobAttemptDurationText({ status: "running" }, NOW)).toBe("—");
  });

  it("运行中但 status 缺失：横线", () => {
    expect(jobAttemptDurationText({ startedAt: new Date(NOW - 5000).toISOString() }, NOW)).toBe("—");
  });

  it("非 duration-live 且无 completedAt（如 canceled）：无法推算，横线", () => {
    expect(jobAttemptDurationText({ status: "canceled", startedAt: new Date(NOW - 5000).toISOString() }, NOW)).toBe(
      "—",
    );
  });

  it("终态（failed，有 completedAt）：completedAt - startedAt", () => {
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

  it("终态但 completedAt 缺失：横线（无法推算结束时刻）", () => {
    expect(jobAttemptDurationText({ status: "success", startedAt: new Date(NOW - 5000).toISOString() }, NOW)).toBe("—");
  });

  it("起始晚于结束（数据异常）：夹为横线", () => {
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
  it("无快照时原样返回（不回退空值）", () => {
    const row = pipelineRow();
    expect(mergePipelineSnapshot(row, undefined)).toBe(row);
  });

  it("合并 pipeline 节点状态（status / startedAt / completedAt / statusRevision）", () => {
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

  it("合并 stage 状态：按 iid 覆盖，live 多出的 stage 追加，无 live stage 时保留初始", () => {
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

  it("流水线状态与 stage 均未变更时复用原对象引用（不生成新引用）", () => {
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
  it("与行顺序无关，取最大/最小 id", () => {
    expect(cursorRange([{ id: 5 }, { id: 1 }, { id: 9 }], r => r.id)).toEqual({ largest: 9, smallest: 1 });
  });

  it("跳过缺失值", () => {
    expect(cursorRange([{ id: null }, { id: 3 }, {}], r => r.id)).toEqual({ largest: 3, smallest: 3 });
  });

  it("空列表返回空边界", () => {
    expect(cursorRange([] as Array<{ id?: number }>, r => r.id)).toEqual({});
  });
});

describe("mergeJobSnapshot", () => {
  it("无快照时原样返回", () => {
    const row = jobRow();
    expect(mergeJobSnapshot(row, undefined)).toBe(row);
  });

  it("按 iid 合并 job 实时状态进 latestAttempt，其它字段保留", () => {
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

  it("快照中无匹配 iid 时原样返回", () => {
    const snapshot: PipelineStateSnapshot = {
      pipelineId: 1,
      pipeline: undefined,
      stages: [],
      jobs: [{ iid: 99, status: "success", revision: 1 }],
    };
    const row = jobRow();
    expect(mergeJobSnapshot(row, snapshot)).toBe(row);
  });

  it("部分 job 事件缺 status 时保留已有 status（不抹成 undefined）", () => {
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

  it("attempt 变化时清掉上一次的失败原因/退出码/完成时间", () => {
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

  it("同一 attempt 内缺字段时仍保留已有终态信息", () => {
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

  it("job 状态 revision 已最新时复用原对象引用（不生成新引用）", () => {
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

  it("无实时 attempt 时原样返回列表引用", () => {
    const list = [attemptRow()];
    expect(mergeLiveAttempt(list, null)).toBe(list);
  });

  it("命中的 attempt 用实时状态覆盖，并带上结束时间", () => {
    const first = attemptRow();
    const list = [first, attemptRow({ attempt: 0, status: "success" })];
    const merged = mergeLiveAttempt(list, attemptRow({ status: "success", completedAt: "2026-01-01T00:01:00Z" }));
    expect(merged[0]?.status).toBe("success");
    expect(merged[0]?.completedAt).toBe("2026-01-01T00:01:00Z");
    // Unmatched entries keep the same reference, so nothing unrelated re-renders.
    expect(merged[1]).toBe(list[1]);
    expect(list[0]?.status).toBe("running");
  });

  it("实时字段缺省时按列表已有值判定无变化，复用原数组", () => {
    const list = [attemptRow()];
    expect(mergeLiveAttempt(list, { attempt: 1, status: "running" })).toBe(list);
  });

  it("列表里没有的新 attempt 前插到最前", () => {
    const list = [attemptRow()];
    const merged = mergeLiveAttempt(list, attemptRow({ attempt: 2, status: "pending", startedAt: null }));
    expect(merged).toHaveLength(2);
    expect(merged[0]?.attempt).toBe(2);
    expect(merged[0]?.status).toBe("pending");
    expect(list).toHaveLength(1);
  });
});

describe("resolveFollowedLogAttempt", () => {
  it("日志 Tab 下新 attempt 覆盖当前查看的 attempt", () => {
    expect(resolveFollowedLogAttempt(1, 2, true)).toBe(2);
  });

  it("不在日志 Tab 时不切换", () => {
    expect(resolveFollowedLogAttempt(1, 2, false)).toBe(1);
  });

  it("更旧的号是用户主动选的历史，不覆盖", () => {
    expect(resolveFollowedLogAttempt(3, 2, true)).toBe(3);
  });

  it("没有实时 attempt 时保持当前", () => {
    expect(resolveFollowedLogAttempt(1, undefined, true)).toBe(1);
  });
});

describe("流水线运行通知", () => {
  it("触发成功通知带前往查看动作，点击落到该运行", () => {
    const open = vi.fn();
    const notice = pipelineTriggeredNotice({ id: 7, iid: 12 }, open);

    expect(notice.kind).toBe("success");
    expect(notice.action?.label).toBe("前往查看");
    notice.action?.run();
    expect(open).toHaveBeenCalledWith(7);
  });

  it("重跑通知文案与触发区分，并指向新运行", () => {
    const open = vi.fn();
    const notice = pipelineRerunNotice(9, open);

    expect(notice.message).toBe("流水线已重跑");
    notice.action?.run();
    expect(open).toHaveBeenCalledWith(9);
  });

  it("缺运行时 id 就不给动作，避免跳到不存在的运行", () => {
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

describe("实时事件隔离", () => {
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

  it("pipeline 1 的事件不应改变 pipeline 2 job 的引用", () => {
    const rows = [rowP1, rowP2];
    const a = mergeJobRows(rows, pid => (pid === 1 ? snap(1, 5, 9) : snap(2, 6, 9)));
    const b = mergeJobRows(rows, pid => (pid === 1 ? snap(1, 5, 10) : snap(2, 6, 9)));
    expect(b[0]).not.toBe(a[0]);
    expect(b[1]).toBe(a[1]);
  });

  it("同 pipeline 内与本 job 无关的事件（其它 iid 变化）不改变本 job 引用", () => {
    const rows = [rowP1];
    const a = mergeJobRows(rows, () => snap(1, 5, 9));
    const b = mergeJobRows(rows, () => ({ ...snap(1, 5, 9), jobs: [{ iid: 999, status: "running", revision: 10 }] }));
    expect(b[0]).toBe(a[0]);
  });

  it("快照内容未变的重复实时事件不重建任何 job 引用", () => {
    const rows = [rowP1, rowP2];
    const a = mergeJobRows(rows, pid => (pid === 1 ? snap(1, 5, 9) : snap(2, 6, 9)));
    const b = mergeJobRows(rows, pid => (pid === 1 ? snap(1, 5, 9) : snap(2, 6, 9)));
    expect(b[0]).toBe(a[0]);
    expect(b[1]).toBe(a[1]);
  });
});

const ragJobs = (...status: JobAttemptStatus[]) => status.map(s => ({ status: s }));

describe("pipelineRag", () => {
  it("成功/失败/取消的终态映射", () => {
    expect(pipelineRag("success")).toBe("green");
    expect(pipelineRag("failed")).toBe("red");
    expect(pipelineRag("canceled")).toBe("red");
  });

  it("运行映射为 blue，其余进行中状态映射为 amber", () => {
    expect(pipelineRag("running")).toBe("blue");
    expect(pipelineRag("created")).toBe("amber");
    expect(pipelineRag("canceling")).toBe("amber");
    expect(pipelineRag("retry_resetting")).toBe("amber");
  });

  it("null / 未知状态 → grey（默认分支）", () => {
    expect(pipelineRag(null)).toBe("grey");
    expect(pipelineRag("weird" as PipelineStatus)).toBe("grey");
    expect(pipelineRag(undefined)).toBe("grey");
  });
});

describe("jobRag", () => {
  it("成功绿 / 失败红", () => {
    expect(jobRag("success")).toBe("green");
    expect(jobRag("failed")).toBe("red");
  });

  it("运行/准备中映射为 blue，其余进行中状态 amber，终态 grey", () => {
    expect(jobRag("running")).toBe("blue");
    expect(jobRag("preparing")).toBe("blue");
    expect(jobRag("manual")).toBe("amber");
    expect(jobRag("canceling")).toBe("amber");
    expect(jobRag("created")).toBe("grey");
    expect(jobRag("skipped")).toBe("grey");
    expect(jobRag("canceled")).toBe("grey");
  });
});

describe("stageRag 聚合", () => {
  it("空 / undefined → grey", () => {
    expect(stageRag([])).toBe("grey");
    expect(stageRag(undefined)).toBe("grey");
    expect(stageRag(null)).toBe("grey");
  });

  it("任一 failed → 整体红（优先于其他）", () => {
    expect(stageRag(ragJobs("success", "failed"))).toBe("red");
    expect(stageRag(ragJobs("failed"))).toBe("red");
  });

  it("全 success → 绿；全终态但含非 success → grey", () => {
    expect(stageRag(ragJobs("success", "success"))).toBe("green");
    expect(stageRag(ragJobs("success", "skipped"))).toBe("grey");
    expect(stageRag(ragJobs("skipped", "canceled"))).toBe("grey");
  });

  it("混合未结束状态（非全终态、无失败）", () => {
    expect(stageRag(ragJobs("success", "running"))).toBe("blue");
    expect(stageRag(ragJobs("running"))).toBe("blue");
    expect(stageRag(ragJobs("success", "preparing"))).toBe("blue");
    expect(stageRag(ragJobs("created", "pending"))).toBe("amber");
  });
});

describe("ragBorder 颜色契约", () => {
  it("各等级映射到统一的语义 token（不各自写死色值）", () => {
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
