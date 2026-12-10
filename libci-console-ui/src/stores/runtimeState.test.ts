/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { RealtimeMessage } from "./realtime";
import type { PipelineStateVO } from "@/api/schema";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { setupPinia } from "@/test-utils/pinia";
import { useAuthStore } from "@/stores/auth";
import { useRuntimeStateStore } from "./runtimeState";

const mocks = vi.hoisted(() => ({
  state: vi.fn(),
  subscribeBatch: vi.fn(),
  unsubscribeBatch: vi.fn(),
  onReconnect: vi.fn(),
  reconnectListeners: new Set<() => void>(),
  handlers: new Map<string, (msg: RealtimeMessage) => void>(),
}));

vi.mock("@/api/pipeline", () => ({
  PipelinesApi: { state: mocks.state },
}));

vi.mock("@/stores/realtime", () => ({
  useRealtimeStore: () => ({
    subscribeBatch: mocks.subscribeBatch,
    unsubscribeBatch: mocks.unsubscribeBatch,
    onReconnect: (cb: () => void) => {
      mocks.reconnectListeners.add(cb);
      return () => mocks.reconnectListeners.delete(cb);
    },
  }),
}));

const ENDPOINTS = {
  subscribe: "/v1/state/subscribe/pipelines",
  unsubscribe: "/v1/state/unsubscribe/pipelines",
};

function batchKey(method: string, pipelineIds: number[]): string {
  return `${method}:${JSON.stringify({ pipelineIds })}`;
}

function emit(node: string, payload: Record<string, unknown>, ids: number[] = [1]): void {
  emitToIds(node, payload, ids);
}

function emitToIds(node: string, payload: Record<string, unknown>, ids: number[]): void {
  mocks.handlers.get(batchKey("/v1/state/subscribe/pipelines", ids))?.({
    method: `/v1/notification/states/${node}`,
    params: payload,
  });
}

function stageEvent(iid: number, revision: number, status: string): Record<string, unknown> {
  return { pipelineId: 1, iid, revision, status };
}

function jobEvent(
  iid: number,
  revision: number,
  status: string,
  over: Record<string, unknown> = {},
): Record<string, unknown> {
  return {
    pipelineId: 1,
    iid,
    revision,
    status,
    attempt: 1,
    stageIid: 1,
    ...over,
  };
}

function stateVO(over: Partial<PipelineStateVO> = {}): PipelineStateVO {
  return {
    pipelineId: 1,
    status: "running",
    revision: 10,
    stages: [
      { iid: 1, status: "running", revision: 5 },
      { iid: 2, status: "waiting", revision: 4 },
    ],
    jobs: [{ pipelineId: 1, iid: 1, stageIid: 1, attempt: 1, status: "running", revision: 6 }],
    ...over,
  };
}

beforeEach(() => {
  vi.useFakeTimers();
  vi.clearAllMocks();
  mocks.handlers.clear();
  mocks.reconnectListeners.clear();
  setupPinia();
  mocks.subscribeBatch.mockImplementation(
    (endpoints: { subscribe: string }, params: { pipelineIds: number[] }, handler: (msg: RealtimeMessage) => void) => {
      mocks.handlers.set(batchKey(endpoints.subscribe, params.pipelineIds), handler);
      return Promise.resolve([]);
    },
  );
});

afterEach(() => {
  vi.restoreAllMocks();
  vi.useRealTimers();
});

async function flushSync(): Promise<void> {
  await vi.advanceTimersByTimeAsync(80 + 1);
}

describe("runtime-state store", () => {
  it("hold + seed：批量订阅单条消息，快照含三节点", async () => {
    mocks.state.mockResolvedValue(stateVO());
    const store = useRuntimeStateStore();
    const release = store.holdPipeline(1);
    await flushSync();

    await vi.waitFor(() => expect(store.snapshotOf(1)?.pipeline).toBeDefined());

    const snap = store.snapshotOf(1)!;
    expect(snap.pipeline?.revision).toBe(10);
    expect(snap.stages.map(s => s.iid)).toEqual([1, 2]);
    expect(snap.jobs.map(j => j.iid)).toEqual([1]);

    expect(mocks.subscribeBatch).toHaveBeenCalledTimes(1);
    expect(mocks.subscribeBatch).toHaveBeenCalledWith(ENDPOINTS, { pipelineIds: [1] }, expect.any(Function));
    release();
  });

  it("重连后回填断线期间的状态变化", async () => {
    mocks.state.mockResolvedValueOnce(stateVO()).mockResolvedValueOnce(stateVO({ status: "success", revision: 20 }));
    const store = useRuntimeStateStore();
    const release = store.holdPipeline(1);
    await flushSync();
    await vi.waitFor(() => expect(store.snapshotOf(1)?.pipeline?.revision).toBe(10));

    for (const listener of mocks.reconnectListeners) {
      listener();
    }
    await vi.waitFor(() => expect(store.snapshotOf(1)?.pipeline?.revision).toBe(20));
    expect(store.snapshotOf(1)?.pipeline?.status).toBe("success");
    release();
  });

  it("重连回填的旧快照不覆盖更高 revision 的实时事件", async () => {
    mocks.state.mockResolvedValue(stateVO());
    const store = useRuntimeStateStore();
    const release = store.holdPipeline(1);
    await flushSync();
    await vi.waitFor(() => expect(store.snapshotOf(1)?.pipeline?.revision).toBe(10));

    emit("pipeline", { pipelineId: 1, revision: 30, status: "failed" });
    expect(store.snapshotOf(1)?.pipeline?.revision).toBe(30);

    for (const listener of mocks.reconnectListeners) {
      listener();
    }
    await flushSync();
    expect(store.snapshotOf(1)?.pipeline?.revision).toBe(30);
    expect(store.snapshotOf(1)?.pipeline?.status).toBe("failed");
    release();
  });

  it("会话切换：丢弃上一个账号的快照与订阅记录", async () => {
    mocks.state.mockResolvedValue(stateVO());
    const auth = useAuthStore();
    auth.$patch({ token: "account-a" });

    const store = useRuntimeStateStore();
    store.holdPipeline(1);
    await flushSync();
    await vi.waitFor(() => expect(store.snapshotOf(1)?.pipeline).toBeDefined());

    auth.$patch({ token: "account-b" });
    expect(store.snapshotOf(1)).toBeUndefined();
  });

  it("seed 响应晚于 token 切换：不把旧账号快照种进新缓存", async () => {
    let resolve!: (vo: PipelineStateVO) => void;
    mocks.state.mockImplementation(() => new Promise<PipelineStateVO>(r => (resolve = r)));
    const auth = useAuthStore();
    auth.$patch({ token: "account-a" });

    const store = useRuntimeStateStore();
    store.holdPipeline(1);
    await flushSync();
    expect(mocks.state).toHaveBeenCalledTimes(1);

    auth.$patch({ token: "account-b" });
    expect(store.snapshotOf(1)).toBeUndefined();

    resolve(stateVO());
    await flushSync();
    expect(store.snapshotOf(1)?.pipeline).toBeUndefined();
  });

  it("订阅 ack 晚于 token 切换：旧回包不占住新账号的订阅", async () => {
    mocks.state.mockResolvedValue(stateVO());
    let resolveAck!: (ids: number[]) => void;
    mocks.subscribeBatch
      .mockImplementationOnce(() => new Promise<number[]>(r => (resolveAck = r)))
      .mockImplementation(() => Promise.resolve([]));
    const auth = useAuthStore();
    auth.$patch({ token: "account-a" });

    const store = useRuntimeStateStore();
    store.holdPipeline(1);
    await flushSync();
    expect(mocks.subscribeBatch).toHaveBeenCalledTimes(1);

    auth.$patch({ token: "account-b" });
    store.snapshotOf(1);
    store.holdPipeline(1);
    resolveAck([]);
    await flushSync();

    expect(mocks.subscribeBatch).toHaveBeenCalledTimes(2);
  });

  it("debounce 合并：同一批次 hold 多个 pipeline 合并为一条批量订阅", async () => {
    mocks.state.mockResolvedValue(stateVO());
    const store = useRuntimeStateStore();
    store.holdPipeline(1);
    store.holdPipeline(2);
    store.holdPipeline(3);
    await flushSync();

    expect(mocks.subscribeBatch).toHaveBeenCalledTimes(1);
    expect(mocks.subscribeBatch).toHaveBeenCalledWith(ENDPOINTS, { pipelineIds: [1, 2, 3] }, expect.any(Function));
  });

  it("页面快速切换：debounce 窗口内退订旧 + 订阅新合并为一次消息", async () => {
    mocks.state.mockResolvedValue(stateVO());
    const store = useRuntimeStateStore();
    const stop1 = store.holdPipeline(1);
    await flushSync();

    stop1();
    store.holdPipeline(2);
    await flushSync();

    expect(mocks.subscribeBatch).toHaveBeenCalledTimes(2);
    expect(mocks.subscribeBatch.mock.calls[1]?.[1]).toEqual({ pipelineIds: [2] });
    expect(mocks.unsubscribeBatch).toHaveBeenCalledTimes(1);
    expect(mocks.unsubscribeBatch).toHaveBeenCalledWith(ENDPOINTS, { pipelineIds: [1] });
  });

  it("统一事件按 node 分发到三节点，revision 乱序/重复丢弃", async () => {
    mocks.state.mockResolvedValue(stateVO());
    const store = useRuntimeStateStore();
    const release = store.holdPipeline(1);
    await flushSync();
    await vi.waitFor(() => expect(store.snapshotOf(1)?.pipeline).toBeDefined());

    emit("stage", stageEvent(1, 8, "success"));
    expect(store.snapshotOf(1)?.stages.find(s => s.iid === 1)?.status).toBe("success");
    emit("stage", stageEvent(1, 3, "failed"));
    emit("stage", stageEvent(1, 5, "failed"));
    expect(store.snapshotOf(1)?.stages.find(s => s.iid === 1)?.status).toBe("success");

    emit("pipeline", { pipelineId: 1, revision: 11, status: "success" });
    expect(store.snapshotOf(1)?.pipeline?.status).toBe("success");
    emit("pipeline", { pipelineId: 1, revision: 9, status: "failed" });
    expect(store.snapshotOf(1)?.pipeline?.status).toBe("success");

    emit("job", jobEvent(1, 9, "success"));
    expect(store.snapshotOf(1)?.jobs.find(j => j.iid === 1)?.status).toBe("success");
    release();
  });

  it("job 事件完整字段映射到快照", async () => {
    mocks.state.mockResolvedValue(stateVO());
    const store = useRuntimeStateStore();
    const release = store.holdPipeline(1);
    await flushSync();
    await vi.waitFor(() => expect(store.snapshotOf(1)?.pipeline).toBeDefined());

    emit(
      "job",
      jobEvent(1, 20, "failed", {
        attempt: 2,
        stageIid: 3,
        runnerId: 5,
        startedAt: "2026-01-01T00:00:00Z",
        completedAt: "2026-01-01T00:01:00Z",
        exitCode: 1,
        failureReason: "boom",
      }),
    );

    expect(store.snapshotOf(1)?.jobs.find(j => j.iid === 1)).toMatchObject({
      pipelineId: 1,
      iid: 1,
      stageIid: 3,
      attempt: 2,
      status: "failed",
      revision: 20,
      runnerId: 5,
      startedAt: "2026-01-01T00:00:00Z",
      completedAt: "2026-01-01T00:01:00Z",
      exitCode: 1,
      failureReason: "boom",
    });
    release();
  });

  it("事件负载非法（缺 revision / node 非法）时丢弃", async () => {
    mocks.state.mockResolvedValue(stateVO());
    const store = useRuntimeStateStore();
    const release = store.holdPipeline(1);
    await flushSync();
    await vi.waitFor(() => expect(store.snapshotOf(1)?.pipeline).toBeDefined());

    emit("stage", { pipelineId: 1, iid: 1, status: "success" }); // missing revision
    emit("unknown", { pipelineId: 1, iid: 1, revision: 99, status: "success" }); // illegal node
    emit("pipeline", { revision: 11, status: "success" }); // missing pipelineId
    expect(store.snapshotOf(1)?.stages.find(s => s.iid === 1)?.status).toBe("running");
    expect(store.snapshotOf(1)?.pipeline?.status).toBe("running");
    release();
  });

  it("release：批量退订", async () => {
    mocks.state.mockResolvedValue(stateVO());
    const store = useRuntimeStateStore();
    const release = store.holdPipeline(1);
    await flushSync();
    await vi.waitFor(() => expect(store.snapshotOf(1)?.pipeline).toBeDefined());

    release();
    await flushSync();
    expect(mocks.unsubscribeBatch).toHaveBeenCalledTimes(1);
    expect(mocks.unsubscribeBatch).toHaveBeenCalledWith(ENDPOINTS, { pipelineIds: [1] });
  });

  it("批量订阅失败：按指数退避重试，达到上限后停止（不再 80ms 空转）", async () => {
    mocks.state.mockResolvedValue(stateVO());
    mocks.subscribeBatch.mockRejectedValue(new Error("transport down"));
    const store = useRuntimeStateStore();
    const release = store.holdPipeline(1);

    await flushSync();
    expect(mocks.subscribeBatch).toHaveBeenCalledTimes(1);

    for (const delay of [1_000, 2_000, 4_000, 8_000, 16_000]) {
      await vi.advanceTimersByTimeAsync(delay);
    }
    // Initial + 5 retries; the 6th failure exceeds the budget and stops scheduling.
    expect(mocks.subscribeBatch).toHaveBeenCalledTimes(6);
    await vi.advanceTimersByTimeAsync(60_000);
    expect(mocks.subscribeBatch).toHaveBeenCalledTimes(6);
    release();
  });

  it("订阅成功后重置重试预算：下一次失败重新从 1s 起步", async () => {
    mocks.state.mockResolvedValue(stateVO());
    mocks.subscribeBatch
      .mockRejectedValueOnce(new Error("down"))
      .mockResolvedValueOnce([])
      .mockRejectedValue(new Error("down"));
    const store = useRuntimeStateStore();
    store.holdPipeline(1);

    await flushSync();
    await vi.advanceTimersByTimeAsync(1_000);
    expect(mocks.subscribeBatch).toHaveBeenCalledTimes(2);

    // A new pipeline fails next; a reset budget retries at 1s instead of escalating from the earlier failure.
    store.holdPipeline(2);
    await flushSync();
    await vi.advanceTimersByTimeAsync(1_000);
    expect(mocks.subscribeBatch).toHaveBeenCalledTimes(4);
  });

  it("批量订阅被 403 拒绝：重新 hold 同一 pipeline 仍会订阅", async () => {
    mocks.state.mockResolvedValue(stateVO());
    mocks.subscribeBatch.mockRejectedValueOnce({ httpStatus: 403, message: "forbidden" }).mockResolvedValue([]);
    const store = useRuntimeStateStore();
    const first = store.holdPipeline(1);
    await flushSync();
    expect(mocks.subscribeBatch).toHaveBeenCalledTimes(1);

    first();
    await flushSync();
    store.holdPipeline(1);
    await flushSync();
    expect(mocks.subscribeBatch).toHaveBeenCalledTimes(2);
  });

  it("批量订阅被 403 拒绝：标记 denied 且不重试", async () => {
    mocks.state.mockResolvedValue(stateVO());
    mocks.subscribeBatch.mockRejectedValue({ httpStatus: 403, message: "forbidden" });
    const store = useRuntimeStateStore();
    const release = store.holdPipeline(1);

    await flushSync();
    expect(mocks.subscribeBatch).toHaveBeenCalledTimes(1);
    await vi.advanceTimersByTimeAsync(60_000);
    expect(mocks.subscribeBatch).toHaveBeenCalledTimes(1);
    release();
  });

  it("seed 失败：保留订阅，快照为空", async () => {
    mocks.state.mockRejectedValue(new Error("boom"));
    const store = useRuntimeStateStore();
    const release = store.holdPipeline(1);
    await flushSync();

    await vi.waitFor(() => expect(mocks.state).toHaveBeenCalled());
    expect(mocks.subscribeBatch).toHaveBeenCalledWith(ENDPOINTS, { pipelineIds: [1] }, expect.any(Function));
    expect(store.snapshotOf(1)?.pipeline).toBeUndefined();
    release();
  });

  it("hold 幂等：重复 hold 只订阅一次、只 seed 一次", async () => {
    mocks.state.mockResolvedValue(stateVO());
    const store = useRuntimeStateStore();
    const r1 = store.holdPipeline(1);
    const r2 = store.holdPipeline(1);
    await flushSync();

    await vi.waitFor(() => expect(store.snapshotOf(1)?.pipeline).toBeDefined());
    expect(mocks.subscribeBatch).toHaveBeenCalledTimes(1);
    expect(mocks.state).toHaveBeenCalledTimes(1);

    r1();
    await flushSync();
    expect(mocks.unsubscribeBatch).not.toHaveBeenCalled(); // count 2→1: no unsubscribe

    r2();
    await flushSync();
    expect(mocks.unsubscribeBatch).toHaveBeenCalledTimes(1); // count 1→0: batch unsubscribe
    expect(mocks.unsubscribeBatch).toHaveBeenCalledWith(ENDPOINTS, { pipelineIds: [1] });
  });

  it("多调用方引用计数：任一 release 不中断其他订阅，全部 release 才退订", async () => {
    mocks.state.mockResolvedValue(stateVO());
    const store = useRuntimeStateStore();
    const r1 = store.holdPipeline(1);
    const r2 = store.holdPipeline(1);
    await flushSync();
    await vi.waitFor(() => expect(store.snapshotOf(1)?.pipeline).toBeDefined());
    expect(mocks.subscribeBatch).toHaveBeenCalledTimes(1);

    r1();
    await flushSync();
    expect(mocks.unsubscribeBatch).not.toHaveBeenCalled();

    // After r1 is released, events must still take effect (r2 holds the subscription).
    emit("stage", stageEvent(1, 8, "success"));
    expect(store.snapshotOf(1)?.stages.find(s => s.iid === 1)?.status).toBe("success");

    r2();
    await flushSync();
    expect(mocks.unsubscribeBatch).toHaveBeenCalledWith(ENDPOINTS, { pipelineIds: [1] });
  });

  it("release 后 seed 完成不触发新订阅（竞态防护）", async () => {
    let resolveState: (v: PipelineStateVO) => void = () => {};
    mocks.state.mockReturnValue(
      new Promise<PipelineStateVO>(resolve => {
        resolveState = resolve;
      }),
    );
    const store = useRuntimeStateStore();
    const release = store.holdPipeline(1);

    release();
    resolveState(stateVO());
    await flushSync();
    await vi.waitFor(() => expect(mocks.state).toHaveBeenCalled());

    expect(mocks.subscribeBatch).not.toHaveBeenCalled();
  });

  it("多 pipeline 隔离：事件只影响对应 pipeline", async () => {
    mocks.state.mockImplementation((req: { id: number }) =>
      Promise.resolve(stateVO({ pipelineId: req.id, revision: req.id * 10 })),
    );
    const store = useRuntimeStateStore();
    const r1 = store.holdPipeline(1);
    const r2 = store.holdPipeline(2);
    await flushSync();
    await vi.waitFor(() => {
      expect(store.snapshotOf(1)?.pipeline).toBeDefined();
      expect(store.snapshotOf(2)?.pipeline).toBeDefined();
    });

    expect(mocks.subscribeBatch).toHaveBeenCalledWith(ENDPOINTS, { pipelineIds: [1, 2] }, expect.any(Function));

    emitToIds("pipeline", { pipelineId: 2, revision: 25, status: "success" }, [1, 2]);
    expect(store.snapshotOf(2)?.pipeline?.status).toBe("success");
    expect(store.snapshotOf(1)?.pipeline?.status).toBe("running");

    r1();
    r2();
  });

  it("批量订阅被拒 id（denied）不再重试", async () => {
    mocks.state.mockResolvedValue(stateVO());
    mocks.subscribeBatch.mockResolvedValue([1]); // server denies pipeline 1
    const store = useRuntimeStateStore();
    const release = store.holdPipeline(1);
    await flushSync();
    await vi.waitFor(() => expect(mocks.subscribeBatch).toHaveBeenCalled());

    // Re-holding a denied pipeline must not re-subscribe: denied is remembered.
    store.holdPipeline(1);
    await flushSync();
    expect(mocks.subscribeBatch).toHaveBeenCalledTimes(1);
    release();
  });

  it("release 幂等：同一持有重复释放不误杀其他持有者", async () => {
    mocks.state.mockResolvedValue(stateVO());
    const store = useRuntimeStateStore();
    const r1 = store.holdPipeline(1);
    const r2 = store.holdPipeline(1);
    await flushSync();

    r1();
    r1(); // releasing twice must be a no-op
    await flushSync();
    expect(mocks.unsubscribeBatch).not.toHaveBeenCalled();

    r2();
    await flushSync();
    expect(mocks.unsubscribeBatch).toHaveBeenCalledWith(ENDPOINTS, { pipelineIds: [1] });
  });

  it("旧持有的迟到 release 不误杀新持有的订阅", async () => {
    mocks.state.mockResolvedValue(stateVO());
    const store = useRuntimeStateStore();
    const r1 = store.holdPipeline(1);
    await flushSync();

    r1();
    store.holdPipeline(1); // re-acquire within the same debounce window
    r1(); // late duplicate release from the old holder
    await flushSync();

    expect(mocks.unsubscribeBatch).not.toHaveBeenCalled();
    expect(mocks.subscribeBatch).toHaveBeenCalledTimes(1);
  });

  it("退订先于订阅回执：回执落地后补发退订，不留幽灵订阅", async () => {
    mocks.state.mockResolvedValue(stateVO());
    let ackSubscribe: (denied: number[]) => void = () => {};
    mocks.subscribeBatch.mockImplementation(
      () =>
        new Promise<number[]>(resolve => {
          ackSubscribe = resolve;
        }),
    );
    const store = useRuntimeStateStore();
    const release = store.holdPipeline(1);
    await flushSync(); // subscription sent, ack not landed yet

    release();
    await flushSync();
    expect(mocks.unsubscribeBatch).not.toHaveBeenCalled(); // no unsubscribe before the ack

    ackSubscribe([]);
    await vi.advanceTimersByTimeAsync(0); // ack lands, then the stale unsubscribe follows
    expect(mocks.unsubscribeBatch).toHaveBeenCalledWith(ENDPOINTS, { pipelineIds: [1] });
  });

  it("未持有的快照有界保留：不会随会话无限增长，但退订后短期仍可读", async () => {
    mocks.state.mockResolvedValue(stateVO());
    const store = useRuntimeStateStore();

    for (let id = 1; id <= 55; id += 1) {
      const release = store.holdPipeline(id);
      await flushSync();
      release();
      await flushSync();
    }

    const cached = Array.from({ length: 55 }, (_, i) => i + 1).filter(id => store.snapshotOf(id) !== undefined);
    expect(cached.length).toBeLessThanOrEqual(50);
    expect(store.snapshotOf(55)).toBeDefined();
  });
});
