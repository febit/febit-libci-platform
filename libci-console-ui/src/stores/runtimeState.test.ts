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
  it("hold + seed: one batch message, snapshot has three nodes", async () => {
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

  it("backfills state changes after reconnect", async () => {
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

  it("stale reconnect snapshot does not override higher revision", async () => {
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

  it("session switch discards old snapshots and subscriptions", async () => {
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

  it("late seed after token switch -> no stale snapshot", async () => {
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

  it("late ack after token switch -> no stale subscription", async () => {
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

  it("debounce merges multiple holds into one batch", async () => {
    mocks.state.mockResolvedValue(stateVO());
    const store = useRuntimeStateStore();
    store.holdPipeline(1);
    store.holdPipeline(2);
    store.holdPipeline(3);
    await flushSync();

    expect(mocks.subscribeBatch).toHaveBeenCalledTimes(1);
    expect(mocks.subscribeBatch).toHaveBeenCalledWith(ENDPOINTS, { pipelineIds: [1, 2, 3] }, expect.any(Function));
  });

  it("fast page switch merges unsubscribe + subscribe", async () => {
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

  it("dispatches events by node, drops stale/duplicate revisions", async () => {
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

  it("job event maps all fields to snapshot", async () => {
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

  it("drops invalid event payloads", async () => {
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

  it("release: batch unsubscribe", async () => {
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

  it("subscribe failure retries with backoff, then stops", async () => {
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

  it("success resets retry budget to 1s", async () => {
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

  it("403 rejected: re-holding same pipeline re-subscribes", async () => {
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

  it("403 rejected: marks denied, no retry", async () => {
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

  it("seed failure keeps subscription, empty snapshot", async () => {
    mocks.state.mockRejectedValue(new Error("boom"));
    const store = useRuntimeStateStore();
    const release = store.holdPipeline(1);
    await flushSync();

    await vi.waitFor(() => expect(mocks.state).toHaveBeenCalled());
    expect(mocks.subscribeBatch).toHaveBeenCalledWith(ENDPOINTS, { pipelineIds: [1] }, expect.any(Function));
    expect(store.snapshotOf(1)?.pipeline).toBeUndefined();
    release();
  });

  it("hold is idempotent: one subscribe, one seed", async () => {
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

  it("ref counting: one release keeps subscription", async () => {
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

  it("late seed after release -> no new subscription", async () => {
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

  it("pipeline isolation: events affect only their pipeline", async () => {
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

  it("denied ids are not retried", async () => {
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

  it("release is idempotent", async () => {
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

  it("late release from old holder keeps new subscription", async () => {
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

  it("unsubscribe before ack: resend after ack, no ghost subscription", async () => {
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

  it("unheld snapshots bounded but briefly readable", async () => {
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
