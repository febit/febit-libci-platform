/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { PipelineStateVO } from "@/api/schema";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { setupPinia } from "@/test-utils/pinia";
import { ackAll, ackRequest, emitEvent, FakeWebSocket, openSocket, sentMessages } from "@/test-utils/websocket";
import { logger } from "@/shared/utils/logger";
import { useRealtimeStore } from "./realtime";
import { useRuntimeStateStore } from "./runtimeState";

const mocks = vi.hoisted(() => ({
  state: vi.fn(),
  token: "Fake admin",
}));

vi.mock("@/api/pipeline", () => ({
  PipelinesApi: { state: mocks.state },
}));

vi.mock("@/stores/auth", () => ({
  useAuthStore: () => ({ token: mocks.token }),
}));

function stateVO(over: Partial<PipelineStateVO> = {}): PipelineStateVO {
  return {
    pipelineId: 1,
    status: "running",
    revision: 10,
    stages: [{ iid: 1, status: "running", revision: 5 }],
    jobs: [{ pipelineId: 1, iid: 1, stageIid: 1, attempt: 1, status: "running", revision: 6 }],
    ...over,
  };
}

beforeEach(() => {
  vi.useFakeTimers();
  FakeWebSocket.instances.length = 0;
  vi.clearAllMocks();
  mocks.token = "Fake admin";
  vi.stubGlobal("WebSocket", FakeWebSocket);
  setupPinia();
});

async function connectAndOpen(realtime: ReturnType<typeof useRealtimeStore>): Promise<FakeWebSocket> {
  await realtime.connect();
  const ws = openSocket();
  ackRequest(ws, "/v1/auth");
  return ws;
}

async function flushAndAckBatch(ws: FakeWebSocket): Promise<void> {
  await vi.advanceTimersByTimeAsync(80 + 1);
  ackRequest(ws, "/v1/state/subscribe/pipelines");
}

afterEach(() => {
  vi.unstubAllGlobals();
  vi.useRealTimers();
});

describe("runtime realtime end-to-end", () => {
  it("hold -> HTTP seed -> WS subscribe -> node events merge -> release unsubscribes", async () => {
    mocks.state.mockResolvedValue(stateVO());
    const realtime = useRealtimeStore();
    const store = useRuntimeStateStore();

    const ws = await connectAndOpen(realtime);
    expect(realtime.status).toBe("connected");

    const release = store.holdPipeline(1);
    await flushAndAckBatch(ws);

    await vi.waitFor(() => expect(store.snapshotOf(1)?.pipeline).toBeDefined());
    expect(store.snapshotOf(1)?.stages.map(s => s.iid)).toEqual([1]);
    expect(store.snapshotOf(1)?.jobs.map(j => j.iid)).toEqual([1]);

    emitEvent(ws, "/v1/notification/states/stage", { pipelineId: 1, iid: 1, revision: 8, status: "success" });
    emitEvent(ws, "/v1/notification/states/pipeline", { pipelineId: 1, revision: 11, status: "success" });
    expect(store.snapshotOf(1)?.stages.find(s => s.iid === 1)?.status).toBe("success");
    expect(store.snapshotOf(1)?.pipeline?.status).toBe("success");

    release();
    await vi.advanceTimersByTimeAsync(80 + 1); // debounce elapses → batch unsubscribe
    expect(sentMessages(ws).some(m => m.method === "/v1/state/unsubscribe/pipelines")).toBe(true);
    realtime.disconnect();
  });

  it("resubscribe after reconnect merges new events", async () => {
    mocks.state.mockResolvedValue(stateVO());
    const realtime = useRealtimeStore();
    const store = useRuntimeStateStore();

    const ws1 = await connectAndOpen(realtime);
    const release = store.holdPipeline(1);
    await flushAndAckBatch(ws1);
    await vi.waitFor(() => expect(store.snapshotOf(1)?.pipeline).toBeDefined());

    ws1.readyState = FakeWebSocket.CLOSED;
    ws1.onclose?.({ code: 4001, reason: "lost" });
    await vi.advanceTimersByTimeAsync(1_500);
    expect(FakeWebSocket.instances.length).toBe(2);
    const ws2 = FakeWebSocket.instances.at(-1)!;
    openSocket(ws2);
    ackRequest(ws2, "/v1/auth");
    await vi.advanceTimersByTimeAsync(0);

    const subReq = sentMessages(ws2).find(m => m.method === "/v1/state/subscribe/pipelines");
    expect(subReq).toBeDefined();
    ws2.onmessage?.({ data: JSON.stringify({ id: subReq?.id, result: {} }) });

    emitEvent(ws2, "/v1/notification/states/job", {
      pipelineId: 1,
      iid: 1,
      revision: 20,
      status: "success",
      attempt: 1,
      stageIid: 1,
    });
    expect(store.snapshotOf(1)?.jobs.find(j => j.iid === 1)?.status).toBe("success");

    release();
    realtime.disconnect();
  });

  it("no event merge after release", async () => {
    mocks.state.mockResolvedValue(stateVO());
    const realtime = useRealtimeStore();
    const store = useRuntimeStateStore();

    const ws = await connectAndOpen(realtime);
    const release = store.holdPipeline(1);
    await flushAndAckBatch(ws);
    await vi.waitFor(() => expect(store.snapshotOf(1)?.pipeline).toBeDefined());

    emitEvent(ws, "/v1/notification/states/stage", { pipelineId: 1, iid: 1, revision: 8, status: "success" });
    expect(store.snapshotOf(1)?.stages.find(s => s.iid === 1)?.status).toBe("success");

    release();
    await vi.advanceTimersByTimeAsync(80 + 1); // debounce elapses → unsubscribe takes effect
    emitEvent(ws, "/v1/notification/states/stage", { pipelineId: 1, iid: 1, revision: 12, status: "failed" });
    expect(store.snapshotOf(1)?.stages.find(s => s.iid === 1)?.status).toBe("success");
    realtime.disconnect();
  });

  it("multiple pipelines isolated: each receives own events", async () => {
    mocks.state.mockImplementation((req: { id: number }) =>
      Promise.resolve(stateVO({ pipelineId: req.id, revision: req.id * 10 })),
    );
    const realtime = useRealtimeStore();
    const store = useRuntimeStateStore();

    const ws = await connectAndOpen(realtime);
    const r1 = store.holdPipeline(1);
    const r2 = store.holdPipeline(2);
    await flushAndAckBatch(ws);
    await vi.waitFor(() => {
      expect(store.snapshotOf(1)?.pipeline).toBeDefined();
      expect(store.snapshotOf(2)?.pipeline).toBeDefined();
    });

    emitEvent(ws, "/v1/notification/states/pipeline", { pipelineId: 2, revision: 25, status: "success" });
    expect(store.snapshotOf(2)?.pipeline?.status).toBe("success");
    expect(store.snapshotOf(1)?.pipeline?.status).toBe("running");

    r1();
    r2();
    realtime.disconnect();
  });

  it("recovers from disconnect during batch subscribe", async () => {
    mocks.state.mockResolvedValue(stateVO());
    const realtime = useRealtimeStore();
    const store = useRuntimeStateStore();

    const ws1 = await connectAndOpen(realtime);
    const r1 = store.holdPipeline(1);
    await flushAndAckBatch(ws1);
    await vi.waitFor(() => expect(store.snapshotOf(1)?.pipeline).toBeDefined());

    // Adding pipeline 2 triggers a new batch subscription ([1,2]); disconnect before the ack makes it reject.
    const r2 = store.holdPipeline(2);
    await vi.advanceTimersByTimeAsync(80 + 1); // debounce → send the batch subscription
    expect(sentMessages(ws1).some(m => m.method === "/v1/state/subscribe/pipelines")).toBe(true);

    ws1.readyState = FakeWebSocket.CLOSED;
    ws1.onclose?.({ code: 4001, reason: "lost" }); // subscription rejects → rollback + reschedule
    await vi.advanceTimersByTimeAsync(0);

    await vi.advanceTimersByTimeAsync(1_500);
    const ws2 = FakeWebSocket.instances.at(-1)!;
    openSocket(ws2);
    ackRequest(ws2, "/v1/auth");
    await vi.advanceTimersByTimeAsync(0);

    const batchReqs = sentMessages(ws2).filter(m => m.method === "/v1/state/subscribe/pipelines");
    expect(batchReqs.length).toBeGreaterThan(0);
    ackAll(ws2, "/v1/state/subscribe/pipelines");
    await vi.advanceTimersByTimeAsync(0);

    emitEvent(ws2, "/v1/notification/states/pipeline", { pipelineId: 2, revision: 30, status: "success" });
    await vi.waitFor(() => expect(store.snapshotOf(2)?.pipeline?.status).toBe("success"));

    r1();
    r2();
    realtime.disconnect();
  });

  it("unknown node type warns, leaves cache untouched", async () => {
    mocks.state.mockResolvedValue(stateVO());
    const realtime = useRealtimeStore();
    const store = useRuntimeStateStore();
    const warn = vi.spyOn(logger, "warn").mockImplementation(() => {});

    const ws = await connectAndOpen(realtime);
    const release = store.holdPipeline(1);
    await flushAndAckBatch(ws);
    await vi.waitFor(() => expect(store.snapshotOf(1)?.pipeline).toBeDefined());
    expect(store.snapshotOf(1)?.pipeline?.status).toBe("running");

    // 后端若引入未对接的节点类型，应告警而非静默丢弃，且不得改写已有缓存。
    emitEvent(ws, "/v1/notification/states/artifact", { pipelineId: 1, revision: 99, status: "success" });
    expect(warn).toHaveBeenCalledWith(
      "runtime-state",
      "Ignoring realtime event for unsupported node type",
      expect.objectContaining({ node: "artifact" }),
    );
    expect(store.snapshotOf(1)?.pipeline?.status).toBe("running");

    warn.mockRestore();
    release();
    realtime.disconnect();
  });
});
