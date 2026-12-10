/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type {
  JobAdminFilter,
  JobAdminVO,
  JobArtifactVO,
  JobAttemptLiteVO,
  JobAttemptStub,
  JobFilter,
  JobPlanVO,
  JobVarVO,
  JobVO,
  KeysetPage,
  LimitQuery,
  PageSizeQuery,
  TracePage,
  TracePageQuery,
} from "@/api/schema";
import type { Page } from "@/shared/contract";

import { signOut } from "@/api/client";
import { apiBase } from "@/config/env";
import { buildAuthHeaders } from "@/shared/auth/requestHeaders";
import { defineApi, GET, LIST, POST, SEARCH, typeOf } from "@/shared/http/dsl";
import { httpErrorMeta, missingContextError, toAppError } from "@/shared/http/error";
import { expandUrl } from "@/shared/http/url";
import i18n from "@/shared/i18n";
import { downloadBlob } from "@/shared/utils/download";

export const JobsApi = defineApi({
  get: GET({
    url: "/jobs/{id}",
    returns: typeOf<JobVO>(),
    path: typeOf<{ id: number }>(),
  }),
  list: LIST({
    url: "/jobs/list",
    returns: typeOf<JobVO[]>(),
    body: typeOf<JobFilter>(),
  }),
  search: SEARCH({
    url: "/jobs/search",
    returns: typeOf<Page<JobVO>>(),
    body: typeOf<JobFilter>(),
  }),
});

export function jobTraceSseUrl(path: { jobId: number; attempt: number }): string {
  return `${apiBase}${expandUrl("/jobs/{jobId}/attempts/{attempt}/trace/sse", path).path}`;
}

export const ProjectJobsApi = defineApi({
  list: LIST({
    url: "/projects/{projectId}/jobs/list",
    returns: typeOf<JobVO[]>(),
    path: typeOf<{ projectId: number }>(),
    query: typeOf<LimitQuery>(),
    body: typeOf<JobFilter>(),
  }),
});

/** Every attempt-scoped endpoint takes the same pair. */
export function jobAttemptPath(job: JobVO | null | undefined): { jobId: number; attempt: number } {
  if (job?.id == null) {
    // Never fall back to 0: `/jobs/0/attempts/1/retry` turns a missing context into an unrelated 404.
    throw missingContextError("job attempt: missing job id");
  }
  return {
    jobId: job.id,
    attempt: job.latestAttempt?.attempt ?? 1,
  };
}

export const JobAttemptsApi = defineApi({
  list: GET({
    url: "/jobs/{jobId}/attempts",
    returns: typeOf<JobAttemptLiteVO[]>(),
    path: typeOf<{ jobId: number }>(),
  }),
  retry: POST({
    url: "/jobs/{jobId}/attempts/{attempt}/retry",
    returns: typeOf<JobAttemptStub>(),
    path: typeOf<{ jobId: number; attempt: number }>(),
  }),
  cancel: POST({
    url: "/jobs/{jobId}/attempts/{attempt}/cancel",
    returns: typeOf<void>(),
    path: typeOf<{ jobId: number; attempt: number }>(),
  }),
  manualConfirm: POST({
    url: "/jobs/{jobId}/attempts/{attempt}/manual/confirm",
    returns: typeOf<void>(),
    path: typeOf<{ jobId: number; attempt: number }>(),
  }),
  manualReject: POST({
    url: "/jobs/{jobId}/attempts/{attempt}/manual/reject",
    returns: typeOf<void>(),
    path: typeOf<{ jobId: number; attempt: number }>(),
  }),
});

export const JobPlanApi = defineApi({
  plan: GET({
    url: "/jobs/{id}/plan",
    returns: typeOf<JobPlanVO>(),
    path: typeOf<{ id: number }>(),
  }),
  vars: GET({
    url: "/jobs/{id}/vars",
    returns: typeOf<JobVarVO[]>(),
    path: typeOf<{ id: number }>(),
  }),
});

export const JobTraceApi = defineApi({
  page: GET({
    url: "/jobs/{jobId}/attempts/{attempt}/trace",
    returns: typeOf<TracePage>(),
    path: typeOf<{ jobId: number; attempt: number }>(),
    query: typeOf<TracePageQuery>(),
  }),
});

export const JobArtifactsApi = defineApi({
  list: GET({
    url: "/jobs/{jobId}/attempts/{attempt}/artifacts",
    returns: typeOf<JobArtifactVO[]>(),
    path: typeOf<{ jobId: number; attempt: number }>(),
  }),
});

// Binary payload: bypasses the JSON envelope.
async function downloadArtifactFrom(url: string, art: JobArtifactVO): Promise<void> {
  const resp = await fetch(url, { headers: buildAuthHeaders() });
  if (!resp.ok) {
    if (resp.status === 401) {
      signOut();
    }
    const { domain, severity } = httpErrorMeta(resp.status);
    // The body carries the server's reason; without it every failure reads as a generic download error.
    const detail = await resp.text().catch(() => "");
    const base = i18n.global.t("error.DOWNLOAD_FAILED");
    const message = detail.trim() ? `${base}: ${detail.trim().slice(0, 200)}` : base;
    throw toAppError(
      "DOWNLOAD_FAILED",
      message,
      domain,
      severity,
      resp.status,
      false,
      resp.headers.get("x-request-id") ?? undefined,
    );
  }
  const safeName = (art.fileName || "artifact").replace(/[\\/\p{Cc}]+/gu, "_");
  downloadBlob(await resp.blob(), safeName);
}

function artifactDownloadPath(prefix: string, art: JobArtifactVO): string {
  return `${apiBase}${
    expandUrl(`${prefix}/jobs/{jobId}/attempts/{attempt}/artifacts/{id}/download`, {
      jobId: art.jobId,
      attempt: art.attempt,
      id: art.id,
    }).path
  }`;
}

export async function downloadArtifact(art: JobArtifactVO): Promise<void> {
  return downloadArtifactFrom(artifactDownloadPath("", art), art);
}

export async function adminDownloadArtifact(art: JobArtifactVO): Promise<void> {
  return downloadArtifactFrom(artifactDownloadPath("/admin", art), art);
}

export function adminJobTraceSseUrl(path: { jobId: number; attempt: number }): string {
  return `${apiBase}${expandUrl("/admin/jobs/{jobId}/attempts/{attempt}/trace/sse", path).path}`;
}

export const AdminJobsApi = defineApi({
  search: SEARCH({
    url: "/admin/jobs/search",
    returns: typeOf<KeysetPage<JobAdminVO>>(),
    query: typeOf<PageSizeQuery>(),
    body: typeOf<JobAdminFilter>(),
  }),
  cancel: POST({
    url: "/admin/jobs/{jobId}/attempts/{attempt}/cancel",
    returns: typeOf<void>(),
    path: typeOf<{ jobId: number; attempt: number }>(),
  }),
  retry: POST({
    url: "/admin/jobs/{jobId}/attempts/{attempt}/retry",
    returns: typeOf<JobAttemptStub>(),
    path: typeOf<{ jobId: number; attempt: number }>(),
  }),
  trace: GET({
    url: "/admin/jobs/{jobId}/attempts/{attempt}/trace",
    returns: typeOf<TracePage>(),
    path: typeOf<{ jobId: number; attempt: number }>(),
    query: typeOf<TracePageQuery>(),
  }),
  artifacts: GET({
    url: "/admin/jobs/{jobId}/attempts/{attempt}/artifacts",
    returns: typeOf<JobArtifactVO[]>(),
    path: typeOf<{ jobId: number; attempt: number }>(),
  }),
  plan: GET({
    url: "/admin/jobs/{jobId}/plan",
    returns: typeOf<JobPlanVO>(),
    path: typeOf<{ jobId: number }>(),
  }),
  vars: GET({
    url: "/admin/jobs/{jobId}/vars",
    returns: typeOf<JobVarVO[]>(),
    path: typeOf<{ jobId: number }>(),
  }),
  attempts: GET({
    url: "/admin/jobs/{jobId}/attempts",
    returns: typeOf<JobAttemptLiteVO[]>(),
    path: typeOf<{ jobId: number }>(),
  }),
});
