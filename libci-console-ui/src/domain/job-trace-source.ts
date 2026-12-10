/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { TraceSource } from "@/shared/trace/source";
import { JobAttemptsApi, JobTraceApi, jobTraceSseUrl } from "@/api";
import { isJobAttemptLive, isJobAttemptTerminal } from "@/domain/pipeline";
import { PAGE_LIMIT } from "@/shared/trace/config";
import { toSlice } from "./trace-page";
import { createTraceSource } from "./trace-stream";

const STATUS_POLL_MS = 5_000;

export function jobTraceSource(jobId: number, attempt: number): TraceSource {
  return createTraceSource({
    logTag: "job-trace",
    logContext: { jobId, attempt },
    fetchPage: async before =>
      toSlice(await JobTraceApi.page({ jobId, attempt, before, limit: PAGE_LIMIT }).toPromise()),
    sseUrl: () => jobTraceSseUrl({ jobId, attempt }),
    poll: {
      intervalMs: STATUS_POLL_MS,
      probe: async () => {
        const list = await JobAttemptsApi.list({ jobId }).toPromise();
        const status = list.find(it => it.attempt === attempt)?.status;
        if (status == null) {
          return null;
        }
        if (isJobAttemptLive(status)) {
          return "live";
        }
        return isJobAttemptTerminal(status) ? "terminal" : null;
      },
    },
  });
}
