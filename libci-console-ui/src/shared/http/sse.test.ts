/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { logger } from "@/shared/utils/logger";
import { consumeSse } from "./sse";

vi.mock("@/shared/utils/logger", () => ({
  logger: { debug: vi.fn(), info: vi.fn(), warn: vi.fn(), error: vi.fn() },
}));

const encoder = new TextEncoder();

function streamOf(chunks: string[]): ReadableStream<Uint8Array> {
  return new ReadableStream({
    start(controller) {
      for (const c of chunks) {
        controller.enqueue(encoder.encode(c));
      }
      controller.close();
    },
  });
}

function mockFetchOk(body: ReadableStream<Uint8Array>): ReturnType<typeof vi.fn> {
  const fn = vi.fn().mockResolvedValue(new Response(body, { status: 200 }));
  vi.stubGlobal("fetch", fn);
  return fn;
}

beforeEach(() => {
  vi.clearAllMocks();
});

afterEach(() => {
  vi.unstubAllGlobals();
});

describe("consumeSse", () => {
  it("解析单个具名事件（JSON data）", async () => {
    const events: Array<[string, unknown]> = [];
    mockFetchOk(streamOf(['event: trace\ndata: {"a":1}\n\n']));
    await consumeSse({
      url: "http://x/stream",
      onEvent: (name, data) => events.push([name, data]),
    });
    expect(events).toEqual([["trace", { a: 1 }]]);
  });

  it("无 event 名时默认为 message", async () => {
    const events: Array<[string, unknown]> = [];
    mockFetchOk(streamOf(["data: hello\n\n"]));
    await consumeSse({ url: "http://x/stream", onEvent: (name, data) => events.push([name, data]) });
    expect(events).toEqual([["message", "hello"]]);
  });

  it("多行 data 以换行拼接", async () => {
    const events: Array<[string, unknown]> = [];
    mockFetchOk(streamOf(["data: line1\ndata: line2\n\n"]));
    await consumeSse({ url: "http://x/stream", onEvent: (name, data) => events.push([name, data]) });
    expect(events).toEqual([["message", "line1\nline2"]]);
  });

  it("data: 空负载也是有效事件（心跳/清空）", async () => {
    const events: Array<[string, unknown]> = [];
    mockFetchOk(streamOf(["event: tick\ndata:\n\n"]));
    await consumeSse({ url: "http://x/stream", onEvent: (name, data) => events.push([name, data]) });
    expect(events).toEqual([["tick", ""]]);
    expect(logger.warn).not.toHaveBeenCalled();
  });

  it("多行 data 首行为空时后续行不被丢弃", async () => {
    const events: Array<[string, unknown]> = [];
    mockFetchOk(streamOf(["data:\ndata: x\n\n"]));
    await consumeSse({ url: "http://x/stream", onEvent: (name, data) => events.push([name, data]) });
    expect(events).toEqual([["message", "\nx"]]);
  });

  it("无换行的超长帧触发错误且缓冲不无限增长", async () => {
    const onEvent = vi.fn();
    const onError = vi.fn();
    const huge = "x".repeat(8 * 1024 * 1024 + 1);
    mockFetchOk(streamOf([`data: ${huge}`]));

    await consumeSse({ url: "http://x/stream", onEvent, onError });

    expect(onError).toHaveBeenCalledTimes(1);
    expect(onError.mock.calls[0]?.[0]).toBeInstanceOf(Error);
    expect(onEvent).not.toHaveBeenCalled();
  });

  it("流结束时的半帧被丢弃（不派发截断事件）", async () => {
    const events: Array<[string, unknown]> = [];
    mockFetchOk(streamOf(['data: {"a":1}\n\ndata: {"b":2']));
    await consumeSse({ url: "http://x/stream", onEvent: (name, data) => events.push([name, data]) });
    expect(events).toEqual([["message", { a: 1 }]]);
  });

  it("连接被拒时 onError 携带 HTTP 状态（供鉴权失败分流）", async () => {
    vi.stubGlobal("fetch", vi.fn().mockResolvedValue(new Response(null, { status: 401 })));
    const onError = vi.fn();
    await consumeSse({ url: "http://x/stream", onError });
    expect(onError).toHaveBeenCalledWith(expect.any(Error), 401);
  });

  it("跳过多事件间的注释行（心跳）", async () => {
    const events: Array<[string, unknown]> = [];
    mockFetchOk(streamOf([": heartbeat comment\nevent: a\ndata: 1\n\n: another\n\nevent: b\ndata: 2\n\n"]));
    await consumeSse({ url: "http://x/stream", onEvent: (name, data) => events.push([name, data]) });
    expect(events).toEqual([
      ["a", 1],
      ["b", 2],
    ]);
  });

  it("分块传输跨块边界不丢帧", async () => {
    const events: Array<[string, unknown]> = [];
    mockFetchOk(streamOf(["event: tr", "ace\nda", 'ta: {"n":', "1}\n\n", "data: 2\n\n"]));
    await consumeSse({ url: "http://x/stream", onEvent: (name, data) => events.push([name, data]) });
    expect(events).toEqual([
      ["trace", { n: 1 }],
      ["message", 2],
    ]);
  });

  it("非 JSON data 透传原始串，但显式标记解析失败并记日志", async () => {
    const events: Array<[string, unknown, boolean | undefined]> = [];
    mockFetchOk(streamOf(["event: x\ndata: not-json\n\n"]));
    await consumeSse({
      url: "http://x/stream",
      onEvent: (name, data, isJson) => events.push([name, data, isJson]),
    });
    expect(events).toEqual([["x", "not-json", false]]);
    expect(logger.warn).toHaveBeenCalledWith("sse", "SSE frame data is not JSON", { event: "x" });
  });

  it("hTTP 非 2xx 触发 onError", async () => {
    const fn = vi.fn().mockResolvedValue(new Response(null, { status: 500 }));
    vi.stubGlobal("fetch", fn);
    const onError = vi.fn();
    await consumeSse({ url: "http://x/stream", onError });
    expect(onError).toHaveBeenCalledTimes(1);
    const err = onError.mock.calls[0]?.[0];
    expect(err?.message).toContain("500");
  });

  it("正常流结束后触发 onClose", async () => {
    const onClose = vi.fn();
    mockFetchOk(streamOf(["data: 1\n\n"]));
    await consumeSse({ url: "http://x/stream", onClose });
    expect(onClose).toHaveBeenCalledTimes(1);
  });

  it("fetch 阶段超过 timeoutMs 触发 onError（服务端不发 header 不永久挂起）", async () => {
    vi.stubGlobal(
      "fetch",
      vi.fn(
        (_url: string, init?: RequestInit) =>
          new Promise<Response>((_resolve, reject) => {
            init?.signal?.addEventListener("abort", () => {
              reject(new DOMException("The operation was aborted.", "AbortError"));
            });
          }),
      ),
    );
    const onError = vi.fn();
    const onClose = vi.fn();

    await consumeSse({ url: "http://x/stream", timeoutMs: 10, onError, onClose });

    expect(onError).toHaveBeenCalledTimes(1);
    const err = onError.mock.calls[0]?.[0] as Error;
    expect(err.message).toContain("timeout");
    expect(onClose).not.toHaveBeenCalled();
  });

  it("abort 中断触发 onClose（非 onError）", async () => {
    const controller = new AbortController();
    const onClose = vi.fn();
    const onError = vi.fn();
    const stream = new ReadableStream<Uint8Array>({
      pull(ctrl) {
        return new Promise<void>(resolve => {
          controller.signal.addEventListener(
            "abort",
            () => {
              ctrl.error(new DOMException("The operation was aborted.", "AbortError"));
              resolve();
            },
            { once: true },
          );
        });
      },
    });
    const fn = vi.fn().mockResolvedValue(new Response(stream, { status: 200 }));
    vi.stubGlobal("fetch", fn);
    const p = consumeSse({ url: "http://x/stream", signal: controller.signal, onClose, onError });
    await new Promise(r => setTimeout(r, 10));
    controller.abort();
    await p;
    expect(onClose).toHaveBeenCalledTimes(1);
    expect(onError).not.toHaveBeenCalled();
  });
});
