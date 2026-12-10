/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { GitRepoLiteVO } from "./git-repo";
import type { JobAttemptStatus } from "./job-attempt";
import type { JobPlanLiteVO } from "./job-plan";
import type { JobSpec } from "./job-spec";
import type { PipelineLiteVO } from "./pipeline";
import type { PipelinePlanLiteVO } from "./pipeline-plan";
import type { ProjectLiteVO } from "./project";
import type { RunnerLiteVO } from "./runner";

export type JobArtifactType = "ARCHIVE" | "UNKNOWN";

export interface TracePageQuery {
  before?: number;
  after?: number;
  limit?: number;
}

export interface JobFilter {
  projectId?: number;
  gitRepoId?: number;
  gitRepoIds?: number[];
  pipelineId?: number;
  pipelinePlanId?: number;
  jobPlanId?: number;
  iid?: number;
  beforeId?: number;
  afterId?: number;
}

export interface JobAdminFilter {
  q?: string;
  projectId?: number;
  gitRepoId?: number;
  pipelineId?: number;
  pipelinePlanId?: number;
  jobPlanId?: number;
  beforeId?: number;
  afterId?: number;
  createdAfter?: string;
  createdBefore?: string;
}

export interface JobAttemptLiteVO {
  id?: string;
  pipelineId?: number;
  jobIid?: number;
  jobId?: number;
  jobPlanId?: number;
  attempt?: number;
  latest?: boolean;
  failureAllowed?: boolean;
  status?: JobAttemptStatus;
  statusRevision?: number;
  runnerId?: number;
  runner?: RunnerLiteVO;
  scheduledAt?: string;
  startedAt?: string;
  completedAt?: string;
  exitCode?: number;
  failureReason?: string;
  manualConfirmedAt?: string;
  manualConfirmedBy?: string;
}

export interface JobVO {
  id?: number;
  iid?: number;
  name?: string | null;
  projectId?: number;
  gitRepoId?: number;
  pipelineId?: number;
  pipelinePlanId?: number;
  jobPlanId?: number;
  createdAt?: string;
  jobPlan?: JobPlanLiteVO;
  project?: ProjectLiteVO;
  gitRepo?: GitRepoLiteVO;
  pipeline?: PipelineLiteVO;
  pipelinePlan?: PipelinePlanLiteVO;
  latestAttempt?: JobAttemptLiteVO;
}

export interface JobAdminVO {
  id: number;
  iid: number;
  name?: string | null;
  projectId: number;
  gitRepoId: number;
  pipelineId: number;
  pipelinePlanId: number;
  jobPlanId: number;
  createdAt: string;
  jobPlan?: JobPlanLiteVO | null;
  project?: ProjectLiteVO | null;
  gitRepo?: GitRepoLiteVO | null;
  pipeline?: PipelineLiteVO | null;
  pipelinePlan?: PipelinePlanLiteVO | null;
  latestAttempt?: JobAttemptLiteVO | null;
}

export interface JobAttrs {
  allowFailure?: boolean;
  refProtected?: boolean;
  sharedEnabled?: boolean;
  allowExitCodes?: number[];
  retryMax?: number;
  retryWhen?: JobSpec.RetryWhen[];
  retryExitCodes?: number[];
}

export interface JobArtifactVO {
  id: string;
  jobId: number;
  attempt: number;
  fileName: string | null;
  size: number;
  type?: JobArtifactType | null;
  format?: string | null;
  createdAt?: string;
}
