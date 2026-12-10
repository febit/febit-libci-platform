/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { JobArtifactVO, JobAttemptLiteVO, JobPlanVO, JobVarVO, JobVO } from "@/api/schema";
import type { AdminCode, MemberCode } from "@/domain/permission";
import type { TraceSource } from "@/shared/trace/source";

export interface JobPanelLoaders {
  plan: (id: number) => Promise<JobPlanVO>;
  vars: (id: number) => Promise<JobVarVO[]>;
  attempts: (jobId: number) => Promise<JobAttemptLiteVO[]>;
  artifacts: (jobId: number, attempt: number) => Promise<JobArtifactVO[]>;
}

export interface JobPanelActions {
  retry: (job: JobVO, attempt: number) => Promise<unknown>;
  cancel: (job: JobVO, attempt: number) => Promise<unknown>;
}

export interface JobPanelPorts {
  loaders?: Partial<JobPanelLoaders>;
  actions?: Partial<JobPanelActions>;
  traceSource?: (jobId: number, attempt: number) => TraceSource;
  downloadArtifact?: (artifact: JobArtifactVO) => Promise<void>;
  canControl?: MemberCode | AdminCode | (MemberCode | AdminCode)[];
}
