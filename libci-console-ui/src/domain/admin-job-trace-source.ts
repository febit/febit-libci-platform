/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { TraceSource } from "@/shared/trace/source";
import { AdminJobsApi, adminJobTraceSseUrl } from "@/api";
import { PAGE_LIMIT } from "@/shared/trace/config";
import { toSlice } from "./trace-page";
import { createTraceSource } from "./trace-stream";

export function adminJobTraceSource(jobId: number, attempt: number): TraceSource {
  return createTraceSource({
    logTag: "admin-job-trace",
    logContext: { jobId, attempt },
    fetchPage: async before =>
      toSlice(await AdminJobsApi.trace({ jobId, attempt, before, limit: PAGE_LIMIT }).toPromise()),
    sseUrl: () => adminJobTraceSseUrl({ jobId, attempt }),
  });
}
