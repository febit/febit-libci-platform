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

  it("request 发送 JSON-RPC 2.0 帧（params 为对象）", () => {
    const pending = protocol.request("/v1/auth", { token: "Fake admin" });
    expect(JSON.parse(sent[0]!)).toEqual({
      jsonrpc: "2.0",
      id: 1,
      method: "/v1/auth",
      params: { token: "Fake admin" },
    });
    void pending;
  });

  it("request 按 id 匹配响应并 resolve result", async () => {
    const pending = protocol.request("/v1/state/subscribe/pipelines", { pipelineIds: [1, 2] });
    sendResponse(1, { result: { ok: [1, 2], denied: [] } });
    await expect(pending).resolves.toEqual({ ok: [1, 2], denied: [] });
  });

  it("error 响应 reject RpcError（code/message）", async () => {
    const pending = protocol.request("/v1/auth", { token: "bad" });
    sendResponse(1, { error: { code: -32601, message: "Method not found" } });
    await expect(pending).rejects.toMatchObject({ code: -32601, message: "Method not found" });
  });

  it("通知分发：前缀匹配，params 透传", () => {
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

  it("通知退订：remove 后不再分发", () => {
    const handler = vi.fn();
    const remove = protocol.onNotification("/v1/notification/states", handler);
    remove();

    protocol.handleMessage(JSON.stringify({ jsonrpc: "2.0", method: "/v1/notification/states/job", params: {} }));
    expect(handler).not.toHaveBeenCalled();
  });

  it("前缀不匹配的通知不分发", () => {
    const handler = vi.fn();
    protocol.onNotification("/v1/notification/states", handler);

    protocol.handleMessage(JSON.stringify({ jsonrpc: "2.0", method: "/v1/notification/runner", params: {} }));
    expect(handler).not.toHaveBeenCalled();
  });

  it("request 超时（30s）reject", async () => {
    const pending = protocol.request("/v1/ping", {});
    await Promise.all([expect(pending).rejects.toThrow(/timeout/), vi.advanceTimersByTimeAsync(30_000 + 10)]);
  });

  it("clear 拒绝全部未决请求（断连防悬挂）", async () => {
    const pending = protocol.request("/v1/state/subscribe/pipelines", { pipelineIds: [1] });
    protocol.clear();
    await expect(pending).rejects.toMatchObject({ code: -32000 });
  });

  it("非法 JSON 静默忽略", () => {
    expect(() => protocol.handleMessage("not-json{")).not.toThrow();
  });

  it("send 同步抛错：request reject 且不残留定时器", async () => {
    const broken = new Jsonrpc2WebSocketProtocol({
      send: () => {
        throw new Error("socket closed");
      },
    });
    await expect(broken.request("/v1/ping", {})).rejects.toThrow("socket closed");
    // clear() must not find the failed request still pending.
    expect(() => broken.clear()).not.toThrow();
  });

  it("单个通知处理器抛错不影响后续处理器", () => {
    const second = vi.fn();
    protocol.onNotification("/v1/notification", () => {
      throw new Error("boom");
    });
    protocol.onNotification("/v1/notification", second);

    protocol.handleMessage(JSON.stringify({ jsonrpc: "2.0", method: "/v1/notification/x", params: {} }));

    expect(second).toHaveBeenCalledTimes(1);
  });

  it("notify 发送无 id 的通知帧", () => {
    protocol.notify("/v1/notification/states/pipeline", { pipelineId: 1 });
    expect(JSON.parse(sent[0]!)).toEqual({
      jsonrpc: "2.0",
      method: "/v1/notification/states/pipeline",
      params: { pipelineId: 1 },
    });
    expect(JSON.parse(sent[0]!)).not.toHaveProperty("id");
  });
});
