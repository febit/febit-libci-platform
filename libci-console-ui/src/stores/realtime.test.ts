/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { setupPinia } from "@/test-utils/pinia";
import { ackRequest, emitEvent, FakeWebSocket, openSocket, sentMessages } from "@/test-utils/websocket";
import { NOTIFY_ERRORS, useRealtimeStore } from "./realtime";

vi.mock("@/stores/auth", () => ({
  useAuthStore: () => ({ token: "Fake token" }),
}));

// Drive a JSON-RPC error response so the protocol rejects the pending request with an RpcError.
function failRequest(ws: FakeWebSocket, method: string, code: number): void {
  const msg = sentMessages(ws).find(m => m.method === method);
  expect(msg?.id).toBeDefined();
  ws.onmessage?.({ data: JSON.stringify({ id: msg?.id, error: { code, message: "fail" } }) });
}

async function connectAndAuth(realtime: ReturnType<typeof useRealtimeStore>): Promise<FakeWebSocket> {
  await realtime.connect();
  const ws = openSocket();
  ackRequest(ws, "/v1/auth");
  await vi.advanceTimersByTimeAsync(0);
  return ws;
}

beforeEach(() => {
  vi.useFakeTimers();
  FakeWebSocket.instances.length = 0;
  vi.stubGlobal("WebSocket", FakeWebSocket);
  setupPinia();
});

afterEach(() => {
  try {
    useRealtimeStore().disconnect();
  } catch {
    // A teardown error must not mask the real test outcome.
  }
  vi.unstubAllGlobals();
  vi.useRealTimers();
});

describe("realtime store", () => {
  it("reconnects with capped exponential backoff", async () => {
    const captured: number[] = [];
    const orig = globalThis.setTimeout;
    vi.spyOn(globalThis, "setTimeout").mockImplementation((cb, d?: number) => {
      if (typeof d === "number") {
        captured.push(d);
      }
      return orig(cb, d);
    });

    const realtime = useRealtimeStore();
    let ws = await connectAndAuth(realtime);
    const reconnectDelays: number[] = [];
    // Six drops: backoff must be 1s, 2s, 4s, 8s, 16s, then capped at 30s (MAX_RECONNECT_DELAY).
    for (let i = 0; i < 6; i++) {
      ws.close(4000, "drop");
      const delay = captured[captured.length - 1]!;
      reconnectDelays.push(delay);
      await vi.advanceTimersByTimeAsync(delay);
      ws = FakeWebSocket.instances.at(-1)!;
      openSocket(ws);
      ackRequest(ws, "/v1/auth");
      await vi.advanceTimersByTimeAsync(0);
    }
    expect(reconnectDelays).toEqual([1000, 2000, 4000, 8000, 16000, 30000]);
    expect(realtime.retryCount).toBe(6);
    vi.restoreAllMocks();
  });

  it("stops reconnect after auth 401", async () => {
    const realtime = useRealtimeStore();
    await realtime.connect();
    const ws = openSocket();
    failRequest(ws, "/v1/auth", 401);
    await vi.advanceTimersByTimeAsync(0);

    expect(realtime.status).toBe("idle");
    expect(realtime.error?.code).toBe(401);

    const instancesBefore = FakeWebSocket.instances.length;
    ws.close(4000, "after");
    await vi.advanceTimersByTimeAsync(50_000);
    // No reconnect scheduled: the socket count stays put and status remains idle.
    expect(FakeWebSocket.instances.length).toBe(instancesBefore);
    expect(realtime.status).toBe("idle");
  });

  it("pauses reconnect offline, resumes online", async () => {
    const realtime = useRealtimeStore();
    const ws = await connectAndAuth(realtime);
    expect(realtime.status).toBe("connected");

    window.dispatchEvent(new Event("offline"));
    expect(realtime.isOnline).toBe(false);
    ws.close(4000, "x");
    await vi.advanceTimersByTimeAsync(60_000);
    // Network paused: no reconnect attempt, socket count unchanged.
    expect(FakeWebSocket.instances.length).toBe(1);

    window.dispatchEvent(new Event("online"));
    await vi.advanceTimersByTimeAsync(0);
    expect(realtime.isOnline).toBe(true);
    expect(FakeWebSocket.instances.length).toBe(2);
  });

  it("batch subscribe partially unsubscribes by id set", async () => {
    const realtime = useRealtimeStore();
    const ws = await connectAndAuth(realtime);

    const sub = realtime.subscribeBatch(
      { subscribe: "/v1/state/subscribe/pipelines", unsubscribe: "/v1/state/unsubscribe/pipelines" },
      { pipelineIds: [1, 2, 3] },
      () => {},
    );
    ackRequest(ws, "/v1/state/subscribe/pipelines");
    await sub;

    expect(realtime.subscribedKeys).toEqual(['/v1/state/subscribe/pipelines:{"pipelineIds":[1,2,3]}']);

    realtime.unsubscribeBatch(
      { subscribe: "/v1/state/subscribe/pipelines", unsubscribe: "/v1/state/unsubscribe/pipelines" },
      { pipelineIds: [1, 2] },
    );

    // Only the kept id remains subscribed, and the dropped ids were sent as a partial unsubscribe.
    expect(realtime.subscribedKeys).toEqual(['/v1/state/subscribe/pipelines:{"pipelineIds":[3]}']);
    const unsub = sentMessages(ws).find(m => m.method === "/v1/state/unsubscribe/pipelines");
    expect(unsub?.params).toEqual({ pipelineIds: [1, 2] });
  });

  it("closes connection on heartbeat timeout", async () => {
    const realtime = useRealtimeStore();
    const ws = await connectAndAuth(realtime);

    await vi.advanceTimersByTimeAsync(130_000);
    // PONG_TIMEOUT + PING_MISSES_BEFORE_CLOSE consecutive misses tear the socket down.
    expect(ws.readyState).toBe(FakeWebSocket.CLOSED);
  });

  it("logs server error notifications", async () => {
    const error = vi.spyOn(console, "error").mockImplementation(() => {});
    const realtime = useRealtimeStore();
    try {
      const ws = await connectAndAuth(realtime);
      emitEvent(ws, NOTIFY_ERRORS, { code: 400, message: "Invalid message format" });

      expect(error).toHaveBeenCalledWith("[realtime]", "Server reported a realtime error", {
        params: { code: 400, message: "Invalid message format" },
      });
    } finally {
      error.mockRestore();
    }
  });
});
