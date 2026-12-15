/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
// Wire protocol: JSON-RPC 2.0, aligned with febit-commons-jsonrpc2.

import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { Jsonrpc2WebSocketProtocol } from "./websocketProtocol";

describe("jsonrpc2WebSocketProtocol", () => {
  let sent: string[];
  let protocol: Jsonrpc2WebSocketProtocol;

  beforeEach(() => {
    vi.useFakeTimers();
    sent = [];
    protocol = new Jsonrpc2WebSocketProtocol({ send: text => sent.push(text) });
  });

  afterEach(() => {
    vi.useRealTimers();
  });

  function sendResponse(id: number, body: Record<string, unknown>): void {
    protocol.handleMessage(JSON.stringify({ jsonrpc: "2.0", id, ...body }));
  }

  it("request sends JSON-RPC 2.0 frame (params is object)", () => {
    const pending = protocol.request("/v1/auth", { token: "Fake admin" });
    expect(JSON.parse(sent[0]!)).toEqual({
      jsonrpc: "2.0",
      id: 1,
      method: "/v1/auth",
      params: { token: "Fake admin" },
    });
    void pending;
  });

  it("request matches response by id and resolves result", async () => {
    const pending = protocol.request("/v1/state/subscribe/pipelines", { pipelineIds: [1, 2] });
    sendResponse(1, { result: { ok: [1, 2], denied: [] } });
    await expect(pending).resolves.toEqual({ ok: [1, 2], denied: [] });
  });

  it("error response rejects RpcError (code/message)", async () => {
    const pending = protocol.request("/v1/auth", { token: "bad" });
    sendResponse(1, { error: { code: -32601, message: "Method not found" } });
    await expect(pending).rejects.toMatchObject({ code: -32601, message: "Method not found" });
  });

  it("notification dispatch: prefix match, params passed through", () => {
    const handler = vi.fn();
    protocol.onNotification("/v1/notification/states", (method, params) => handler(method, params));

    protocol.handleMessage(
      JSON.stringify({
        jsonrpc: "2.0",
        method: "/v1/notification/states/pipeline",
        params: { pipelineId: 42, status: "running" },
      }),
    );

    expect(handler).toHaveBeenCalledWith("/v1/notification/states/pipeline", { pipelineId: 42, status: "running" });
  });

  it("unsubscribe: no dispatch after remove", () => {
    const handler = vi.fn();
    const remove = protocol.onNotification("/v1/notification/states", handler);
    remove();

    protocol.handleMessage(JSON.stringify({ jsonrpc: "2.0", method: "/v1/notification/states/job", params: {} }));
    expect(handler).not.toHaveBeenCalled();
  });

  it("notification with non-matching prefix not dispatched", () => {
    const handler = vi.fn();
    protocol.onNotification("/v1/notification/states", handler);

    protocol.handleMessage(JSON.stringify({ jsonrpc: "2.0", method: "/v1/notification/runner", params: {} }));
    expect(handler).not.toHaveBeenCalled();
  });

  it("request timeout (30s) rejects", async () => {
    const pending = protocol.request("/v1/ping", {});
    await Promise.all([expect(pending).rejects.toThrow(/timeout/), vi.advanceTimersByTimeAsync(30_000 + 10)]);
  });

  it("clear rejects all pending requests (no hang on disconnect)", async () => {
    const pending = protocol.request("/v1/state/subscribe/pipelines", { pipelineIds: [1] });
    protocol.clear();
    await expect(pending).rejects.toMatchObject({ code: -32000 });
  });

  it("invalid JSON silently ignored", () => {
    expect(() => protocol.handleMessage("not-json{")).not.toThrow();
  });

  it("synchronous send throw: request rejects with no leftover timer", async () => {
    const broken = new Jsonrpc2WebSocketProtocol({
      send: () => {
        throw new Error("socket closed");
      },
    });
    await expect(broken.request("/v1/ping", {})).rejects.toThrow("socket closed");
    // clear() must not find the failed request still pending.
    expect(() => broken.clear()).not.toThrow();
  });

  it("one notification handler throw does not affect later handlers", () => {
    const second = vi.fn();
    protocol.onNotification("/v1/notification", () => {
      throw new Error("boom");
    });
    protocol.onNotification("/v1/notification", second);

    protocol.handleMessage(JSON.stringify({ jsonrpc: "2.0", method: "/v1/notification/x", params: {} }));

    expect(second).toHaveBeenCalledTimes(1);
  });

  it("notify sends frame without id", () => {
    protocol.notify("/v1/notification/states/pipeline", { pipelineId: 1 });
    expect(JSON.parse(sent[0]!)).toEqual({
      jsonrpc: "2.0",
      method: "/v1/notification/states/pipeline",
      params: { pipelineId: 1 },
    });
    expect(JSON.parse(sent[0]!)).not.toHaveProperty("id");
  });
});
