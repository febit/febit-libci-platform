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
  it("parses single named event (JSON data)", async () => {
    const events: Array<[string, unknown]> = [];
    mockFetchOk(streamOf(['event: trace\ndata: {"a":1}\n\n']));
    await consumeSse({
      url: "http://x/stream",
      onEvent: (name, data) => events.push([name, data]),
    });
    expect(events).toEqual([["trace", { a: 1 }]]);
  });

  it("defaults to message when no event name", async () => {
    const events: Array<[string, unknown]> = [];
    mockFetchOk(streamOf(["data: hello\n\n"]));
    await consumeSse({ url: "http://x/stream", onEvent: (name, data) => events.push([name, data]) });
    expect(events).toEqual([["message", "hello"]]);
  });

  it("multi-line data joined with newlines", async () => {
    const events: Array<[string, unknown]> = [];
    mockFetchOk(streamOf(["data: line1\ndata: line2\n\n"]));
    await consumeSse({ url: "http://x/stream", onEvent: (name, data) => events.push([name, data]) });
    expect(events).toEqual([["message", "line1\nline2"]]);
  });

  it("empty data: payload is a valid event (heartbeat / clear)", async () => {
    const events: Array<[string, unknown]> = [];
    mockFetchOk(streamOf(["event: tick\ndata:\n\n"]));
    await consumeSse({ url: "http://x/stream", onEvent: (name, data) => events.push([name, data]) });
    expect(events).toEqual([["tick", ""]]);
    expect(logger.warn).not.toHaveBeenCalled();
  });

  it("empty first data line does not drop following lines", async () => {
    const events: Array<[string, unknown]> = [];
    mockFetchOk(streamOf(["data:\ndata: x\n\n"]));
    await consumeSse({ url: "http://x/stream", onEvent: (name, data) => events.push([name, data]) });
    expect(events).toEqual([["message", "\nx"]]);
  });

  it("oversized frame without newline errors and buffer stays bounded", async () => {
    const onEvent = vi.fn();
    const onError = vi.fn();
    const huge = "x".repeat(8 * 1024 * 1024 + 1);
    mockFetchOk(streamOf([`data: ${huge}`]));

    await consumeSse({ url: "http://x/stream", onEvent, onError });

    expect(onError).toHaveBeenCalledTimes(1);
    expect(onError.mock.calls[0]?.[0]).toBeInstanceOf(Error);
    expect(onEvent).not.toHaveBeenCalled();
  });

  it("partial frame at stream end discarded (no truncated event)", async () => {
    const events: Array<[string, unknown]> = [];
    mockFetchOk(streamOf(['data: {"a":1}\n\ndata: {"b":2']));
    await consumeSse({ url: "http://x/stream", onEvent: (name, data) => events.push([name, data]) });
    expect(events).toEqual([["message", { a: 1 }]]);
  });

  it("rejected connection -> onError carries HTTP status (for auth failure handling)", async () => {
    vi.stubGlobal("fetch", vi.fn().mockResolvedValue(new Response(null, { status: 401 })));
    const onError = vi.fn();
    await consumeSse({ url: "http://x/stream", onError });
    expect(onError).toHaveBeenCalledWith(expect.any(Error), 401);
  });

  it("skips comment lines between events (heartbeat)", async () => {
    const events: Array<[string, unknown]> = [];
    mockFetchOk(streamOf([": heartbeat comment\nevent: a\ndata: 1\n\n: another\n\nevent: b\ndata: 2\n\n"]));
    await consumeSse({ url: "http://x/stream", onEvent: (name, data) => events.push([name, data]) });
    expect(events).toEqual([
      ["a", 1],
      ["b", 2],
    ]);
  });

  it("chunked transfer keeps frames across chunk boundaries", async () => {
    const events: Array<[string, unknown]> = [];
    mockFetchOk(streamOf(["event: tr", "ace\nda", 'ta: {"n":', "1}\n\n", "data: 2\n\n"]));
    await consumeSse({ url: "http://x/stream", onEvent: (name, data) => events.push([name, data]) });
    expect(events).toEqual([
      ["trace", { n: 1 }],
      ["message", 2],
    ]);
  });

  it("non-JSON data passed through with parse failure marked and logged", async () => {
    const events: Array<[string, unknown, boolean | undefined]> = [];
    mockFetchOk(streamOf(["event: x\ndata: not-json\n\n"]));
    await consumeSse({
      url: "http://x/stream",
      onEvent: (name, data, isJson) => events.push([name, data, isJson]),
    });
    expect(events).toEqual([["x", "not-json", false]]);
    expect(logger.warn).toHaveBeenCalledWith("sse", "SSE frame data is not JSON", { event: "x" });
  });

  it("non-2xx HTTP triggers onError", async () => {
    const fn = vi.fn().mockResolvedValue(new Response(null, { status: 500 }));
    vi.stubGlobal("fetch", fn);
    const onError = vi.fn();
    await consumeSse({ url: "http://x/stream", onError });
    expect(onError).toHaveBeenCalledTimes(1);
    const err = onError.mock.calls[0]?.[0];
    expect(err?.message).toContain("500");
  });

  it("onClose fires after normal stream end", async () => {
    const onClose = vi.fn();
    mockFetchOk(streamOf(["data: 1\n\n"]));
    await consumeSse({ url: "http://x/stream", onClose });
    expect(onClose).toHaveBeenCalledTimes(1);
  });

  it("fetch over timeoutMs triggers onError (no permanent hang when server sends no header)", async () => {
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

  it("abort triggers onClose (not onError)", async () => {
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
