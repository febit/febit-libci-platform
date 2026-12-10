/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { JobAttrs } from "./job";
import type { JobSpec } from "./job-spec";

/** `value` is null for masked/file variables: the backend never returns their values. */
export interface JobVarVO {
  key?: string;
  value?: string | null;
  masked?: boolean;
  file?: boolean;
}

export interface JobPlanLiteVO {
  id?: number;
  iid?: number;
  name?: string;
  slug?: string;
  pipelinePlanId?: number;
  gitRepoId?: number;
  stageIid?: number;
  stage?: string;
}

export interface JobRelation {
  job?: number;
  dependsOn?: number;
  optional?: boolean;
  artifacts?: boolean;
}

export interface JobDependency {
  scope?: Scope;
  job?: string;
  project?: string;
  ref?: string;
  pipeline?: string;
  parallel?: JobSpec.Parallel;
  optional?: boolean;
  artifacts?: boolean;
}

export interface JobPlanVO {
  id?: number;
  iid?: number;
  projectId?: number;
  pipelinePlanId?: number;
  gitRepoId?: number;
  name?: string;
  slug?: string;
  stageIid?: number;
  stage?: string;
  matrixIid?: number;
  matrixTotal?: number;
  matrixVars?: Record<string, string>;
  spec?: JobSpec;
  relations?: JobRelation[];
  dependencies?: JobDependency[];
  attrs?: JobAttrs;
  createdAt?: string;
  updatedAt?: string;
}

export type Scope = "EARLIER_STAGE" | "SAME_OR_EARLIER_STAGE" | "PROJECT" | "PIPELINE";
