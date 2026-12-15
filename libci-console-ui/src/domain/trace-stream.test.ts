/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { TracePage } from "@/api/schema";
import type { Slice } from "@/shared/trace/buffer";
import type { TraceSink } from "@/shared/trace/source";
import type { TracePollResult, TraceStreamConfig } from "./trace-stream";
import { createTraceSource } from "./trace-stream";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { signOut } from "@/api/client";
import { consumeSse } from "@/shared/http/sse";
import { PAGE_LIMIT, SSE_TIMEOUT_MS } from "@/shared/trace/config";
import { logger } from "@/shared/utils/logger";

vi.mock("@/api/client", () => ({
  buildAuthHeaders: vi.fn(() => ({})),
  signOut: vi.fn(),
}));
vi.mock("@/shared/http/sse", () => ({
  consumeSse: vi.fn((opts: { signal?: AbortSignal; onClose?: () => void }) => {
    opts.signal?.addEventListener("abort", () => opts.onClose?.(), { once: true });
    return Promise.resolve();
  }),
}));
vi.mock("@/shared/utils/logger", () => ({
  logger: { debug: vi.fn(), info: vi.fn(), warn: vi.fn(), error: vi.fn() },
}));

const stream = vi.mocked(consumeSse);
const logout = vi.mocked(signOut);

type StreamOptions = Parameters<typeof consumeSse>[0];

function slice(over: Partial<Slice> = {}): Slice {
  return {
    lines: [{ text: "a\n" }],
    anchor: 1,
    total: 1,
    finished: false,
    before: null,
    lastLineComplete: true,
    ...over,
  };
}

function frame(over: Partial<TracePage> = {}): TracePage {
  return {
    lines: [{ text: "a\n" }],
    startLine: 1,
    nextAfter: 2,
    totalLines: 1,
    truncated: false,
    lastLineComplete: true,
    finished: false,
    ...over,
  };
}

function config(over: Partial<TraceStreamConfig> = {}): TraceStreamConfig {
  return {
    logTag: "test-trace",
    logContext: { jobId: 1, attempt: 2 },
    fetchPage: vi.fn(async () => slice()),
    sseUrl: () => "/trace/sse",
    ...over,
  };
}

function sinkSpy(): TraceSink & { calls: string[]; slices: unknown[] } {
  const s = {
    calls: [] as string[],
    slices: [] as unknown[],
    onSnapshot(value: unknown) {
      s.calls.push("snapshot");
      s.slices.push(value);
    },
    onSlice(value: unknown) {
      s.calls.push("slice");
      s.slices.push(value);
    },
    onFinished() {
      s.calls.push("finished");
    },
    onError() {
      s.calls.push("error");
    },
  };
  return s;
}

function lastStream(): StreamOptions {
  const opts = stream.mock.calls.at(-1)?.[0];
  if (!opts) {
    throw new Error("no trace stream opened");
  }
  return opts;
}

async function subscribe(
  cfg: TraceStreamConfig,
): Promise<{ sink: ReturnType<typeof sinkSpy>; sub: { dispose: () => void } }> {
  const sink = sinkSpy();
  const sub = createTraceSource(cfg).subscribe(sink);
  await vi.waitFor(() => expect(sink.calls).toContain("snapshot"));
  return { sink, sub };
}

beforeEach(() => {
  vi.clearAllMocks();
});

afterEach(() => {
  vi.useRealTimers();
});

describe("createTraceSource / transport", () => {
  it("fetchLatest / fetchBefore: passes through before cursor", async () => {
    const fetchPage = vi.fn(async (before?: number) => slice({ anchor: before ?? 5 }));
    const source = createTraceSource(config({ fetchPage }));

    await source.fetchLatest();
    expect(fetchPage).toHaveBeenCalledWith();
    await source.fetchBefore(3);
    expect(fetchPage).toHaveBeenCalledWith(3);
  });

  it("non-terminal snapshot: opens stream by cursor with auth headers and timeout", async () => {
    const { sink, sub } = await subscribe(config());
    await vi.waitFor(() => expect(stream).toHaveBeenCalledTimes(1));

    expect(sink.calls).toEqual(["snapshot"]);
    expect(stream).toHaveBeenCalledWith(
      expect.objectContaining({
        url: `/trace/sse?after=2&limit=${PAGE_LIMIT}`,
        headers: {},
        timeoutMs: SSE_TIMEOUT_MS,
      }),
    );
    sub.dispose();
  });

  it("trace frames: drops malformed, delivers valid, resets retry budget", async () => {
    const { sink, sub } = await subscribe(config());
    await vi.waitFor(() => expect(stream).toHaveBeenCalledTimes(1));

    lastStream().onEvent?.("trace", "not-json");
    lastStream().onEvent?.("trace", {});
    expect(sink.calls).toEqual(["snapshot"]);

    lastStream().onEvent?.("trace", frame({ startLine: 3, lines: [{ text: "c\n" }] }));
    expect(sink.calls).toEqual(["snapshot", "slice"]);
    expect(sink.slices[1]).toEqual(expect.objectContaining({ anchor: 3 }));
    sub.dispose();
  });

  it("finished event: ends without reconnecting", async () => {
    const { sink, sub } = await subscribe(config());
    await vi.waitFor(() => expect(stream).toHaveBeenCalledTimes(1));
    vi.useFakeTimers();

    lastStream().onEvent?.("finished", {});
    expect(sink.calls).toEqual(["snapshot", "finished"]);
    await vi.advanceTimersByTimeAsync(60_000);
    expect(stream).toHaveBeenCalledTimes(1);
    sub.dispose();
  });

  it("server_unavailable: reconnects at fixed interval, not treated as finished", async () => {
    const { sink, sub } = await subscribe(config());
    await vi.waitFor(() => expect(stream).toHaveBeenCalledTimes(1));
    vi.useFakeTimers();

    lastStream().onEvent?.("server_unavailable", {});
    expect(logger.info).toHaveBeenCalledWith(
      "test-trace",
      expect.stringContaining("Server node unavailable"),
      expect.objectContaining({ jobId: 1, attempt: 2 }),
    );
    expect(sink.calls).not.toContain("finished");

    await vi.advanceTimersByTimeAsync(2_000);
    expect(stream).toHaveBeenCalledTimes(1);
    await vi.advanceTimersByTimeAsync(8_000);
    expect(stream).toHaveBeenCalledTimes(2);
    sub.dispose();
  });

  it("terminated: backs off exponentially, abort onClose does not double-charge budget", async () => {
    const { sub } = await subscribe(config());
    await vi.waitFor(() => expect(stream).toHaveBeenCalledTimes(1));
    vi.useFakeTimers();

    lastStream().onEvent?.("terminated", {});
    await vi.advanceTimersByTimeAsync(2_000);
    expect(stream).toHaveBeenCalledTimes(2);
    await vi.advanceTimersByTimeAsync(8_000);
    expect(stream).toHaveBeenCalledTimes(2);
    sub.dispose();
  });

  it("budget exhausted: clean EOF opens no stream", async () => {
    const { sub } = await subscribe(config());
    await vi.waitFor(() => expect(stream).toHaveBeenCalledTimes(1));
    vi.useFakeTimers();

    for (const delay of [2_000, 4_000, 8_000, 16_000, 32_000]) {
      lastStream().onError?.(new Error("down"), 500);
      await vi.advanceTimersByTimeAsync(delay);
    }
    const exhaustedCalls = stream.mock.calls.length;

    lastStream().onClose?.();
    await vi.advanceTimersByTimeAsync(64_000);
    expect(stream).toHaveBeenCalledTimes(exhaustedCalls);
    sub.dispose();
  });

  it("dispose: cancels scheduled retry", async () => {
    const { sub } = await subscribe(config());
    await vi.waitFor(() => expect(stream).toHaveBeenCalledTimes(1));
    vi.useFakeTimers();

    lastStream().onError?.(new Error("down"), 500);
    sub.dispose();
    await vi.advanceTimersByTimeAsync(60_000);
    expect(stream).toHaveBeenCalledTimes(1);
  });

  it("late SSE frame after dispose is dropped", async () => {
    const { sink, sub } = await subscribe(config());
    await vi.waitFor(() => expect(stream).toHaveBeenCalledTimes(1));

    sub.dispose();
    lastStream().onEvent?.("trace", frame());
    expect(sink.calls).toEqual(["snapshot"]);
  });

  it("initial snapshot failure: reports error, opens no stream", async () => {
    const fetchPage = vi.fn(async () => {
      throw new Error("boom");
    });
    const sink = sinkSpy();
    const sub = createTraceSource(config({ fetchPage })).subscribe(sink);

    await vi.waitFor(() => expect(sink.calls).toContain("error"));
    expect(stream).not.toHaveBeenCalled();
    sub.dispose();
  });

  it("401 / 403: signs out and opens no stream", async () => {
    for (const status of [401, 403]) {
      vi.clearAllMocks();
      const { sub } = await subscribe(config());
      await vi.waitFor(() => expect(stream).toHaveBeenCalledTimes(1));
      vi.useFakeTimers();

      lastStream().onError?.(new Error("unauthorized"), status);
      expect(logout).toHaveBeenCalledTimes(1);
      await vi.advanceTimersByTimeAsync(60_000);
      expect(stream).toHaveBeenCalledTimes(1);
      sub.dispose();
      vi.useRealTimers();
    }
  });

  it("outer error: reports error and does not reconnect", async () => {
    stream.mockRejectedValueOnce(new Error("setup"));
    const { sink, sub } = await subscribe(config());

    await vi.waitFor(() => expect(sink.calls).toContain("error"));
    expect(logger.warn).toHaveBeenCalledWith(
      "test-trace",
      expect.stringContaining("outside the read loop"),
      expect.any(Error),
    );
    vi.useFakeTimers();
    await vi.advanceTimersByTimeAsync(60_000);
    expect(stream).toHaveBeenCalledTimes(1);
    sub.dispose();
  });
});

describe("createTraceSource / poll", () => {
  it("probe=live: opens stream", async () => {
    const probe = vi.fn(async () => "live" as const);
    const { sub } = await subscribe(config({ poll: { intervalMs: 5_000, probe } }));

    await vi.waitFor(() => expect(stream).toHaveBeenCalledTimes(1));
    expect(probe).toHaveBeenCalled();
    sub.dispose();
  });

  it("probe=terminal: takes last-page snapshot and ends, no stream", async () => {
    const fetchPage = vi
      .fn<() => Promise<Slice>>()
      .mockResolvedValueOnce(slice())
      .mockResolvedValueOnce(slice({ finished: true, lines: [] }));
    const probe = vi.fn(async () => "terminal" as const);
    const { sink, sub } = await subscribe(config({ fetchPage, poll: { intervalMs: 5_000, probe } }));

    await vi.waitFor(() => expect(sink.calls).toContain("finished"));
    expect(sink.calls).toEqual(["snapshot", "snapshot", "finished"]);
    expect(fetchPage).toHaveBeenCalledTimes(2);
    expect(stream).not.toHaveBeenCalled();
    sub.dispose();
  });

  it("probe=null: no action this round", async () => {
    const probe = vi.fn(async () => null);
    const { sink, sub } = await subscribe(config({ poll: { intervalMs: 5_000, probe } }));
    vi.useFakeTimers();

    await vi.advanceTimersByTimeAsync(10_000);
    expect(stream).not.toHaveBeenCalled();
    expect(sink.calls).not.toContain("finished");
    sub.dispose();
  });

  it("probe error: reports error only, no end or stream", async () => {
    const probe = vi.fn(async () => {
      throw new Error("status down");
    });
    const { sink, sub } = await subscribe(config({ poll: { intervalMs: 5_000, probe } }));

    await vi.waitFor(() => expect(sink.calls).toContain("error"));
    expect(sink.calls).not.toContain("finished");
    expect(stream).not.toHaveBeenCalled();
    sub.dispose();
  });

  it("late probe after dispose opens no stream", async () => {
    let resolveProbe!: (result: TracePollResult) => void;
    const probe = vi.fn(
      () =>
        new Promise<TracePollResult>(resolve => {
          resolveProbe = resolve;
        }),
    );
    const { sub } = await subscribe(config({ poll: { intervalMs: 5_000, probe } }));
    await vi.waitFor(() => expect(probe).toHaveBeenCalled());

    sub.dispose();
    resolveProbe("live");
    await Promise.resolve();
    expect(stream).not.toHaveBeenCalled();
  });
});
