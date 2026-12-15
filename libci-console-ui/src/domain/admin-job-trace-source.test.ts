/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { TracePage } from "@/api/schema";
import type { TraceSink } from "@/shared/trace/source";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { AdminJobsApi } from "@/api";
import { consumeSse } from "@/shared/http/sse";
import { fromPromise } from "@/shared/source";
import { PAGE_LIMIT, SSE_TIMEOUT_MS } from "@/shared/trace/config";
import { adminJobTraceSource } from "./admin-job-trace-source";

vi.mock("@/api", () => ({
  AdminJobsApi: { trace: vi.fn() },
  adminJobTraceSseUrl: ({ jobId, attempt }: { jobId: number; attempt: number }): string =>
    `/api/v1/admin/jobs/${jobId}/attempts/${attempt}/trace/sse`,
}));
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

const trace = vi.mocked(AdminJobsApi.trace);
const stream = vi.mocked(consumeSse);

function tracePage(over: Partial<TracePage> = {}): TracePage {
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

function sinkSpy(): TraceSink & { calls: string[] } {
  const s = {
    calls: [] as string[],
    onSnapshot() {
      s.calls.push("snapshot");
    },
    onSlice() {
      s.calls.push("slice");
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

beforeEach(() => {
  vi.clearAllMocks();
  trace.mockReturnValue(fromPromise(Promise.resolve(tracePage())));
});

afterEach(() => {
  vi.useRealTimers();
});

describe("adminJobTraceSource", () => {
  it("fetchLatest / fetchBefore: fetches via API and passes cursor through", async () => {
    trace.mockReturnValue(fromPromise(Promise.resolve(tracePage({ startLine: 5, totalLines: 20, nextBefore: 4 }))));
    const source = adminJobTraceSource(1, 2);

    const slice = await source.fetchLatest();
    expect(slice).toEqual({
      lines: tracePage().lines,
      anchor: 5,
      total: 20,
      finished: false,
      before: 4,
      lastLineComplete: true,
    });
    expect(trace).toHaveBeenCalledWith({ jobId: 1, attempt: 2, before: undefined, limit: PAGE_LIMIT });

    await source.fetchBefore(3);
    expect(trace).toHaveBeenLastCalledWith({ jobId: 1, attempt: 2, before: 3, limit: PAGE_LIMIT });
  });

  it("non-terminal snapshot: opens admin stream by cursor, no status polling", async () => {
    const sink = sinkSpy();
    const sub = adminJobTraceSource(1, 2).subscribe(sink);

    await vi.waitFor(() => expect(stream).toHaveBeenCalledTimes(1));
    expect(sink.calls).toEqual(["snapshot"]);
    expect(stream).toHaveBeenCalledWith(
      expect.objectContaining({
        url: `/api/v1/admin/jobs/1/attempts/2/trace/sse?after=2&limit=${PAGE_LIMIT}`,
        headers: {},
        timeoutMs: SSE_TIMEOUT_MS,
      }),
    );
    sub.dispose();
  });

  it("terminal snapshot: delivers snapshot and end frame, no stream", async () => {
    trace.mockReturnValue(fromPromise(Promise.resolve(tracePage({ finished: true }))));
    const sink = sinkSpy();
    const sub = adminJobTraceSource(1, 2).subscribe(sink);

    await vi.waitFor(() => expect(sink.calls).toContain("finished"));
    expect(sink.calls).toEqual(["snapshot", "finished"]);
    expect(stream).not.toHaveBeenCalled();
    sub.dispose();
  });
});
