/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { JobAttemptLiteVO, TracePage } from "@/api/schema";
import type { TraceSink } from "@/shared/trace/source";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { JobAttemptsApi, JobTraceApi } from "@/api";
import { consumeSse } from "@/shared/http/sse";
import { fromPromise } from "@/shared/source";
import { PAGE_LIMIT } from "@/shared/trace/config";
import { jobTraceSource } from "./job-trace-source";

vi.mock("@/api", () => ({
  JobTraceApi: { page: vi.fn() },
  JobAttemptsApi: { list: vi.fn() },
  jobTraceSseUrl: ({ jobId, attempt }: { jobId: number; attempt: number }): string =>
    `/api/v1/jobs/${jobId}/attempts/${attempt}/trace/sse`,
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

const page = vi.mocked(JobTraceApi.page);
const listAttempts = vi.mocked(JobAttemptsApi.list);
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

function attemptVO(status: JobAttemptLiteVO["status"]): JobAttemptLiteVO {
  return {
    id: "1",
    jobIid: 1,
    jobId: 1,
    jobPlanId: 1,
    attempt: 2,
    latest: true,
    failureAllowed: false,
    status,
    statusRevision: 1,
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
  page.mockReturnValue(fromPromise(Promise.resolve(tracePage())));
});

afterEach(() => {
  vi.useRealTimers();
});

describe("jobTraceSource", () => {
  it("fetchLatest：按 API 取数并映射为 Slice", async () => {
    page.mockReturnValue(fromPromise(Promise.resolve(tracePage({ startLine: 5, totalLines: 20, nextBefore: 4 }))));

    const slice = await jobTraceSource(1, 2).fetchLatest();
    expect(slice).toEqual({
      lines: tracePage().lines,
      anchor: 5,
      total: 20,
      finished: false,
      before: 4,
      lastLineComplete: true,
    });
    expect(page).toHaveBeenCalledWith({ jobId: 1, attempt: 2, before: undefined, limit: PAGE_LIMIT });
  });

  it("fetchBefore：透传 before 游标", async () => {
    await jobTraceSource(1, 2).fetchBefore(3);
    expect(page).toHaveBeenCalledWith({ jobId: 1, attempt: 2, before: 3, limit: PAGE_LIMIT });
  });

  it("状态轮询 running：开流", async () => {
    listAttempts.mockReturnValue(fromPromise(Promise.resolve([attemptVO("running")])));
    const sink = sinkSpy();
    const sub = jobTraceSource(1, 2).subscribe(sink);

    await vi.waitFor(() => expect(stream).toHaveBeenCalledTimes(1));
    expect(listAttempts).toHaveBeenCalledWith({ jobId: 1 });
    expect(stream).toHaveBeenCalledWith(
      expect.objectContaining({ url: expect.stringContaining("/jobs/1/attempts/2/trace/sse") }),
    );
    sub.dispose();
  });

  it("状态轮询终态：取末页快照并结束，不开流", async () => {
    page
      .mockReturnValueOnce(fromPromise(Promise.resolve(tracePage())))
      .mockReturnValueOnce(fromPromise(Promise.resolve(tracePage({ finished: true }))));
    listAttempts.mockReturnValue(fromPromise(Promise.resolve([attemptVO("success")])));
    const sink = sinkSpy();
    const sub = jobTraceSource(1, 2).subscribe(sink);

    await vi.waitFor(() => expect(sink.calls).toContain("finished"));
    expect(sink.calls).toEqual(["snapshot", "snapshot", "finished"]);
    expect(page).toHaveBeenCalledTimes(2);
    expect(stream).not.toHaveBeenCalled();
    sub.dispose();
  });
});
