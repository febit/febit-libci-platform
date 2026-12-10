/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { GitRepoLiteVO } from "./git-repo";
import type { ProjectLiteVO } from "./project";

export interface RunnerMaintenanceForm {
  enabled?: boolean;
  locked?: boolean;
  maintenanceNote: string;
}

export interface RunnerConfig {
  gpus?: string;
}

export interface RunnerFeatures {
  variables?: boolean;
  image?: boolean;
  services?: boolean;
  artifacts?: boolean;
  cache?: boolean;
  fallbackCacheKeys?: boolean;
  shared?: boolean;
  uploadMultipleArtifacts?: boolean;
  uploadRawArtifacts?: boolean;
  session?: boolean;
  terminal?: boolean;
  refspecs?: boolean;
  masking?: boolean;
  proxy?: boolean;
  rawVariables?: boolean;
  artifactsExclude?: boolean;
  multiBuildSteps?: boolean;
  traceReset?: boolean;
  traceChecksum?: boolean;
  traceSize?: boolean;
  vaultSecrets?: boolean;
  cancelable?: boolean;
  returnExitCode?: boolean;
  serviceVariables?: boolean;
  serviceMultipleAliases?: boolean;
  imageExecutorOpts?: boolean;
  serviceExecutorOpts?: boolean;
  cancelGracefully?: boolean;
  nativeStepsIntegration?: boolean;
  twoPhaseJobCommit?: boolean;
  jobInputs?: boolean;
}

export interface RunnerInfo {
  name?: string;
  version?: string;
  revision?: string;
  platform?: string;
  architecture?: string;
  executor?: string;
  shell?: string;
  features?: RunnerFeatures;
  config?: RunnerConfig;
  labels?: Record<string, string>;
}

export interface RunnerBasicVO {
  id: number;
  name?: string | null;
  accessLevel?: RunnerAccessLevel | null;
  runUntagged: boolean;
  timeoutMaxSec?: number | null;
  description?: string | null;
  tags?: string[] | null;
}

export interface RunnerMaintenanceVO {
  id: number;
  enabled: boolean;
  locked: boolean;
  maintenanceNote?: string | null;
}

export interface RunnerVO {
  id?: number;
  name?: string;
  systemId?: string;
  scope?: RunnerScope;
  projectId?: number;
  gitRepoId?: number;
  accessLevel?: RunnerAccessLevel;
  locked?: boolean;
  runUntagged?: boolean;
  enabled?: boolean;
  deregisteredAt?: string | null;
  timeoutMaxSec?: number;
  info?: RunnerInfo;
  tags?: string[];
  description?: string;
  maintenanceNote?: string;
  createdAt?: string;
  updatedAt?: string;
  createdBy?: string;
  createdByName?: string;
  updatedBy?: string;
  deletedAt?: string;
  deletedBy?: string;
  project?: ProjectLiteVO;
  gitRepo?: GitRepoLiteVO;
}

export interface RunnerBasicUpdateForm {
  name?: string;
  accessLevel?: RunnerAccessLevel;
  runUntagged?: boolean;
  timeoutMaxSec?: number;
  description?: string;
  tags?: string[];
}

export interface RunnerFilter {
  q?: string;
  systemId?: string;
  scope?: RunnerScope;
  projectId?: number;
  gitRepoId?: number;
  accessLevel?: RunnerAccessLevel;
  locked?: boolean;
  runUntagged?: boolean;
  enabled?: boolean;
}

export interface RunnerLiteVO {
  id?: number;
  name?: string;
  scope?: RunnerScope;
  locked?: boolean;
  enabled?: boolean;
  tags?: string[];
}

export interface RunnerCreateForm {
  name: string;
  accessLevel?: RunnerAccessLevel;
  locked?: boolean;
  runUntagged?: boolean;
  enabled?: boolean;
  timeoutMaxSec?: number;
  tags?: string[];
  description?: string;
  maintenanceNote?: string;
}

export interface RunnerTokenVO {
  id?: number;
  token?: string;
  tokenExpiresAt?: string;
  tokenObtainedAt?: string;
  jobAttemptId?: string;
}

export interface RunnerStateVO {
  online?: boolean;
}

export type RunnerScope = "SYSTEM" | "PROJECT" | "GIT_REPO";

export type RunnerAccessLevel = "not_protected" | "ref_protected";
