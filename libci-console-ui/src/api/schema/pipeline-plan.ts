/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { GitCommitLiteVO } from "./git-commit";
import type { GitRepoLiteVO } from "./git-repo";
import type { JobRelation } from "./job-plan";
import type { JobSpec } from "./job-spec";

export type PipelineSource =
  | "api"
  | "chat"
  | "external"
  | "external_pull_request_event"
  | "merge_request_event"
  | "ondemand_dast_scan"
  | "ondemand_dast_validation"
  | "parent_pipeline"
  | "pipeline"
  | "push"
  | "schedule"
  | "security_orchestration_policy"
  | "trigger"
  | "web"
  | "webide";

export interface PipelinePlanLiteVO {
  id?: number;
  name?: string;
  source?: PipelineSource;
  gitRepoId?: number;
  ref?: string;
  commitSha?: string;
  commitTitle?: string;
  entry?: string;
  stageCount?: number;
  jobCount?: number;
  stages?: StagePlanVO[];
  gitCommit?: GitCommitLiteVO;
}

export interface StagePlanVO {
  iid?: number;
  name?: string;
  slug?: string;
}

export interface PipelinePlanFilter {
  gitRepoId?: number;
  ref?: string;
  entry?: string;
}

export interface PipelinePlanBriefVO {
  id?: number;
  gitRepoId?: number;
  gitRepo?: GitRepoLiteVO;
  ref?: string;
  name?: string;
  entry?: string;
  stageCount?: number;
  jobCount?: number;
  stages?: StagePlanVO[];
  relations?: JobRelation[];
  options?: PipelinePlanOptions;
  createdAt?: string;
  updatedAt?: string;
}

export interface PipelinePlanJobDependency {
  scope?: "EARLIER_STAGE" | "SAME_OR_EARLIER_STAGE" | "PROJECT" | "PIPELINE";
  job?: string;
  project?: string;
  ref?: string;
  pipeline?: string;
  parallel?: unknown;
}

export interface PipelinePlanRawJob {
  name?: string;
  stage?: string;
  if?: string | null;
  image?: string | null;
  services?: JobSpec[];
  cache?: JobSpec[];
  dependencies?: PipelinePlanJobDependency[];
  needs?: unknown;
  inherit?: unknown;
  trigger?: unknown;
  retry?: unknown;
  timeout?: number | null;
  allowFailure?: boolean | null;
  rules?: JobSpec.Rule[];
  attrs?: Record<string, unknown>;
  environment?: unknown;
  artifacts?: unknown;
  script?: unknown;
  afterScript?: unknown;
  beforeScript?: unknown;
  coverage?: string | null;
}

export interface PipelinePlanRawVO {
  stages?: StagePlanVO[];
  jobs?: PipelinePlanRawJob[];
  relations?: PipelinePlanJobDependency[];
}

export type PipelinePlanExplanation = Record<string, unknown>;

export interface CompiledVariables {
  empty?: boolean;

  [key: string]: unknown;
}

export interface CompiledWorkflow {
  name?: string;
  autoCancel?: AutoCancel;
  rules?: JobSpec.Rule[];
}

export interface CompiledProfileVO {
  variables?: CompiledVariables;
  workflow?: CompiledWorkflow;
  stages?: string[];
  jobs?: Record<string, JobSpec>;
}

export interface PipelineTriggerForm {
  variables?: Record<string, string>;
  gitRepoId: number;
  /** Branch or tag, short or qualified. A commit id belongs in `commitSha` and is rejected here. */
  ref: string;
  commitSha?: string;
  entry?: string;
  varNamespace?: string | null;
}

export interface AutoCancel {
  onNewCommit?: OnNewCommit;
  onJobFailure?: OnJobFailure;
}

export interface PipelinePlanOptions {
  autoCancel?: AutoCancel;
}

export interface PipelinePlanVO {
  id?: number;
  name?: string;
  gitRepoId?: number;
  gitRepo?: GitRepoLiteVO;
  ref?: string;
  entry?: string;
  stageCount?: number;
  jobCount?: number;
  stages?: StagePlanVO[];
  relations?: JobRelation[];
  inputs?: Record<string, string>;
  declaredVars?: Record<string, string>;
  options?: PipelinePlanOptions;
  createdAt?: string;
  updatedAt?: string;
}

export type OnNewCommit = "conservative" | "interruptible" | "none";

export type OnJobFailure = "all" | "none";

export interface StageDisplay extends StagePlanVO {
  active?: boolean;
}
