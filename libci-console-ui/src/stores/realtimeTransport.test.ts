/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { setupPinia } from "@/test-utils/pinia";
import { ackAll, ackRequest, emitEvent, FakeWebSocket, openSocket, sentMessages } from "@/test-utils/websocket";
import type { RealtimeTransport } from "./realtimeTransport";
import { useRealtimeTransport } from "./realtimeTransport";

// Fixed token for the auth handshake; the token-watch path is exercised via `reauthenticate()` directly.
const mocks = vi.hoisted(() => ({ token: "Fake token" }));
vi.mock("@/stores/auth", () => ({
  useAuthStore: () => ({
    get token() {
      return mocks.token;
    },
  }),
}));

// Drive a JSON-RPC error response so the protocol rejects the pending request with an RpcError.
function failRequest(ws: FakeWebSocket, method: string, code: number): void {
  const msg = sentMessages(ws).find(m => m.method === method);
  expect(msg?.id).toBeDefined();
  ws.onmessage?.({ data: JSON.stringify({ id: msg?.id, error: { code, message: "fail" } }) });
}

// Every `it` creates its own transport instance; keep them all so `afterEach` can tear every one down.
// A leaked pending reconnect timer from an untorn instance would otherwise pollute the next test's spy.
let transport: RealtimeTransport;
const transports: RealtimeTransport[] = [];

beforeEach(() => {
  vi.useFakeTimers();
  FakeWebSocket.instances.length = 0;
  vi.clearAllMocks();
  mocks.token = "Fake token";
  vi.stubGlobal("WebSocket", FakeWebSocket);
  setupPinia();
  transport = useRealtimeTransport();
  transports.push(transport);
});

afterEach(() => {
  for (const t of transports) {
    try {
      t.disconnect();
    } catch {
      // Teardown must not mask the real test outcome.
    }
  }
  transports.length = 0;
  vi.unstubAllGlobals();
  vi.useRealTimers();
});

async function connectAndAuth(): Promise<FakeWebSocket> {
  await transport.connect();
  const ws = openSocket();
  ackRequest(ws, "/v1/auth");
  await vi.advanceTimersByTimeAsync(0);
  return ws;
}

describe("realtime transport", () => {
  it("connect -> open -> auth ack -> connected, fires onOpen", async () => {
    const opened: number[] = [];
    transport.onOpen(() => opened.push(1));

    const ws = await connectAndAuth();

    expect(transport.status.value).toBe("connected");
    expect(transport.isConnected()).toBe(true);
    expect(opened).toEqual([1]);
    expect(sentMessages(ws).some(m => m.method === "/v1/auth")).toBe(true);
  });

  it("request resolves result, notify sends directly", async () => {
    const ws = await connectAndAuth();

    const pending = transport.request("/v1/state/subscribe/pipelines", { pipelineIds: [1] });
    ackRequest(ws, "/v1/state/subscribe/pipelines");
    await expect(pending).resolves.toEqual({});

    transport.notify("/v1/state/unsubscribe/pipelines", { pipelineIds: [1] });
    const unsub = sentMessages(ws).find(m => m.method === "/v1/state/unsubscribe/pipelines");
    expect(unsub?.params).toEqual({ pipelineIds: [1] });
  });

  it("forwards server notifications via onNotification", async () => {
    const got: { method: string; params: unknown }[] = [];
    transport.onNotification((method, params) => got.push({ method, params }));

    const ws = await connectAndAuth();
    emitEvent(ws, "/v1/notification/states/pipeline", { pipelineId: 1, status: "success" });

    expect(got).toEqual([{ method: "/v1/notification/states/pipeline", params: { pipelineId: 1, status: "success" } }]);
  });

  it("system/unavailable intercepted: no forward, reset backoff, 1001 close, reconnect", async () => {
    const got: string[] = [];
    transport.onNotification(method => got.push(method));

    // One spy for the whole case; the reconnect delay is the trailing non-connectTimer entry.
    const delays: number[] = [];
    const orig = globalThis.setTimeout;
    const spy = vi.spyOn(globalThis, "setTimeout").mockImplementation((cb, d?: number) => {
      if (typeof d === "number") {
        delays.push(d);
      }
      return orig(cb, d);
    });

    // Climb the backoff with two drops so retryCount reaches 2, proving the reset below matters.
    let ws = await connectAndAuth();
    for (let i = 0; i < 2; i++) {
      ws.close(4000, "drop");
      await vi.advanceTimersByTimeAsync(delays[delays.length - 1]!);
      ws = FakeWebSocket.instances.at(-1)!;
      openSocket(ws);
      ackRequest(ws, "/v1/auth");
      await vi.advanceTimersByTimeAsync(0);
    }
    expect(transport.retryCount.value).toBe(2);

    // The notification is intercepted: not forwarded, socket detached with a 1001 close.
    emitEvent(ws, "/v1/notification/system/unavailable", {});
    expect(got).toEqual([]);
    expect(ws.readyState).toBe(FakeWebSocket.CLOSED);

    // Backoff reset: the 1001 path schedules a 1s reconnect, not the 8s it would be at retryCount 2.
    await vi.advanceTimersByTimeAsync(1000);
    const reconnectAfterSystem = [...delays].reverse().find(d => d !== 15_000);
    expect(reconnectAfterSystem).toBe(1000);
    expect(FakeWebSocket.instances.length).toBe(4); // initial + 2 drops + 1 system-driven reconnect
    spy.mockRestore();
  });

  it("reconnects with exponential backoff capped at 30s", async () => {
    const delays: number[] = [];
    const orig = globalThis.setTimeout;
    vi.spyOn(globalThis, "setTimeout").mockImplementation((cb, d?: number) => {
      if (typeof d === "number") {
        delays.push(d);
      }
      return orig(cb, d);
    });

    let ws = await connectAndAuth();
    const reconnectDelays: number[] = [];
    for (let i = 0; i < 6; i++) {
      ws.close(4000, "drop");
      // Each close schedules exactly one reconnect; the trailing entry is its delay (connectTimer noise lands earlier).
      reconnectDelays.push(delays[delays.length - 1]!);
      await vi.advanceTimersByTimeAsync(reconnectDelays[reconnectDelays.length - 1]!);
      ws = FakeWebSocket.instances.at(-1)!;
      openSocket(ws);
      ackRequest(ws, "/v1/auth");
      await vi.advanceTimersByTimeAsync(0);
    }

    expect(reconnectDelays).toEqual([1000, 2000, 4000, 8000, 16000, 30000]);
    expect(transport.retryCount.value).toBe(6);
    vi.restoreAllMocks();
  });

  it("auth 401 stops reconnect and fires onAuthFailed", async () => {
    const authFailed: unknown[] = [];
    transport.onAuthFailed(() => authFailed.push("called"));

    await transport.connect();
    const ws = openSocket();
    // Auth request is in flight; reject it with 401 before any ack.
    failRequest(ws, "/v1/auth", 401);
    await vi.advanceTimersByTimeAsync(0);

    expect(transport.status.value).toBe("idle");
    expect(transport.error.value?.code).toBe(401);
    expect(authFailed).toHaveLength(1);

    const before = FakeWebSocket.instances.length;
    ws.close(4000, "after");
    await vi.advanceTimersByTimeAsync(50_000);
    // No reconnect scheduled: the socket count stays put and status remains idle.
    expect(FakeWebSocket.instances.length).toBe(before);
    expect(transport.status.value).toBe("idle");
  });

  it("pauses reconnect offline, resumes online", async () => {
    const ws = await connectAndAuth();
    expect(transport.status.value).toBe("connected");
    expect(transport.isOnline.value).toBe(true);

    window.dispatchEvent(new Event("offline"));
    expect(transport.isOnline.value).toBe(false);
    ws.close(4000, "x");
    await vi.advanceTimersByTimeAsync(60_000);
    // Network paused: no reconnect attempt, socket count unchanged.
    expect(FakeWebSocket.instances.length).toBe(1);

    window.dispatchEvent(new Event("online"));
    await vi.advanceTimersByTimeAsync(0);
    expect(transport.isOnline.value).toBe(true);
    // Reconnect on coming back online.
    expect(FakeWebSocket.instances.length).toBe(2);
  });

  it("closes connection on heartbeat timeout", async () => {
    const ws = await connectAndAuth();
    await vi.advanceTimersByTimeAsync(130_000);
    // PONG_TIMEOUT + PING_MISSES_BEFORE_CLOSE consecutive misses tear the socket down.
    expect(ws.readyState).toBe(FakeWebSocket.CLOSED);
  });

  it("reauthenticate resends /v1/auth when connected", async () => {
    const ws = await connectAndAuth();
    const authCountBefore = sentMessages(ws).filter(m => m.method === "/v1/auth").length;

    // Fire the re-auth, assert the request went out, then ack so the pending request resolves.
    const reauth = transport.reauthenticate();
    const authReqs = sentMessages(ws).filter(m => m.method === "/v1/auth");
    expect(authReqs.length).toBe(authCountBefore + 1);
    ackAll(ws, "/v1/auth");
    await reauth;
    expect(transport.status.value).toBe("connected");
  });

  it("resubscribe failed 1001 keeps backoff, not 1s", async () => {
    await connectAndAuth();
    transport.retryCount.value = 2;

    transport.closeWithGoingAway("resubscribe failed");
    await vi.advanceTimersByTimeAsync(1000);
    expect(FakeWebSocket.instances.length).toBe(1);

    await vi.advanceTimersByTimeAsync(3000);
    expect(FakeWebSocket.instances.length).toBe(2);
  });

  it("server going away 1001 resets backoff and reconnects", async () => {
    await connectAndAuth();
    transport.retryCount.value = 2;

    transport.closeWithGoingAway("server going away");
    await vi.advanceTimersByTimeAsync(1000);
    expect(FakeWebSocket.instances.length).toBe(2);
    const ws2 = FakeWebSocket.instances.at(-1)!;
    expect(ws2.readyState).toBe(FakeWebSocket.CONNECTING);
  });
});
