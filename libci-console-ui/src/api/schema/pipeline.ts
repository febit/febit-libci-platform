/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { GitRepoLiteVO } from "./git-repo";
import type { JobAttemptStatus } from "./job-attempt";
import type { PipelinePlanLiteVO } from "./pipeline-plan";
import type { ProjectLiteVO } from "./project";

export interface PipelineStatsQuery {
  gitRepoIds?: number[];
}

export interface PipelineFilter {
  planId?: number;
  projectId?: number;
  gitRepoId?: number;
  gitRepoIds?: number[];
  status?: PipelineStatus;
  beforeIid?: number;
  afterIid?: number;
}

export interface PipelineAdminFilter {
  planId?: number;
  projectId?: number;
  gitRepoId?: number;
  status?: PipelineStatus;
  beforeId?: number;
  beforeIid?: number;
  afterIid?: number;
  createdAfter?: string;
  createdBefore?: string;
}

export interface PipelineVO {
  id?: number;
  iid?: number;
  projectId?: number;
  planId?: number;
  gitRepoId?: number;
  status?: PipelineStatus;
  statusRevision?: number;
  stageCount?: number;
  startedAt?: string;
  completedAt?: string;
  failureReason?: string;
  createdAt?: string;
  updatedAt?: string;
  du?: number;
  triggeredBy?: string;
  triggeredByName?: string;
  plan?: PipelinePlanLiteVO;
  gitRepo?: GitRepoLiteVO;
  stageStates?: StageStateVO[];
}

export interface PipelineAdminVO {
  id: number;
  iid: number;
  projectId: number;
  planId: number;
  gitRepoId: number;
  status: PipelineStatus;
  statusRevision: number;
  stageCount: number;
  startedAt?: string | null;
  completedAt?: string | null;
  failureReason?: string | null;
  createdAt: string;
  updatedAt: string;
  triggeredBy: string;
  triggeredByName?: string | null;
  plan?: PipelinePlanLiteVO | null;
  gitRepo?: GitRepoLiteVO | null;
  project?: ProjectLiteVO | null;
}

export interface StageStateVO {
  iid?: number;
  status?: StageStatus;
  startedAt?: string | null;
  completedAt?: string | null;
  revision?: number;
}

export interface PipelineLiteVO {
  id?: number;
  iid?: number;
  planId?: number;
  gitRepoId?: number;
  status?: PipelineStatus;
  stageCount?: number;
  startedAt?: string;
  completedAt?: string;
  failureReason?: string;
  createdAt?: string;
  plan?: PipelinePlanLiteVO;
  gitRepo?: GitRepoLiteVO;
}

export interface PipelineStub {
  pipelineId?: number;
}

export interface PipelineStatsVO {
  all?: number;
  running?: number;
  success?: number;
  failed?: number;
  canceled?: number;
}

export interface JobStateVO {
  jobId?: number;
  pipelineId?: number;
  iid?: number;
  stageIid?: number;
  attempt?: number;
  status?: JobAttemptStatus;
  runnerId?: number | null;
  scheduledAt?: string | null;
  startedAt?: string | null;
  completedAt?: string | null;
  exitCode?: number | null;
  failureReason?: string | null;
  revision?: number;
}

export interface PipelineStateVO {
  pipelineId?: number;
  status?: PipelineStatus;
  stageCount?: number;
  stageIid?: number;
  initiatedAt?: string | null;
  revision?: number;
  startedAt?: string | null;
  completedAt?: string | null;
  stages?: StageStateVO[];
  jobs?: JobStateVO[];
}

export type PipelineStatus =
  | "created"
  | "running"
  | "retry_resetting"
  | "canceling"
  | "success"
  | "failed"
  | "canceled";

export type StageStatus = "waiting" | "running" | "canceling" | "skipped" | "canceled" | "failed" | "success";
