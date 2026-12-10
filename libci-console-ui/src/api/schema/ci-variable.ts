/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
export interface CiVariableUpsertForm {
  key: string;
  rawValue?: string | null;
  namespace?: string | null;
  kind?: CiVariableKind | null;
  description?: string | null;
  protected?: boolean | null;
  masked?: boolean | null;
  raw?: boolean | null;
  hidden?: boolean | null;
}

export interface CiSettingsUpsertForm {
  value: unknown;
}

export interface CiVariableUnmaskQuery {
  unmasked?: boolean;
}

export type CiSettingsEmptyForm = Record<string, never>;

export interface CiSettingsFilter {
  gitRepoId?: number;
  projectId?: number;
  keys?: CiOption[];
}

export interface CiSettingsVO {
  gitRepoId?: number;
  projectId?: number;
  key?: CiOption;
  value?: unknown;
  createdAt?: string;
  updatedAt?: string;
  createdBy?: string;
  updatedBy?: string;
}

export interface CiVariableFilter {
  scope?: CiVariableScope;
  projectId?: number;
  gitRepoId?: number;
  key?: string;
  namespace?: string;
  kind?: CiVariableKind;
  masked?: boolean;
  protected?: boolean;
  unmasked?: boolean;
}

export type CiVariableKind = "ENV" | "FILE";

export type CiVariableScope = "SYSTEM" | "PROJECT" | "GIT_REPO";

/** Wire contract: variables without a namespace are stored as `-`; filters match exactly, so "all" must pass it. */
export const UNIVERSAL_VAR_NAMESPACE = "-";

export type CiOption =
  | "REPO_CONFIG_PATH"
  | "REPO_GIT_DEPTH"
  | "REPO_PROTECTED_REFS"
  | "REPO_DEFAULT_BRANCH"
  | "RUNNERS_SHARED_ENABLED"
  | "WORKFLOW_AUTO_CANCEL"
  | "WORKFLOW_BUILD_TIMEOUT"
  | "STORAGE_KEEP_LATEST_ARTIFACT"
  | "FEATURE_AUTO_DEVOPS";

export interface CiVariableVO {
  id: number;
  scope: CiVariableScope;
  projectId?: number | null;
  gitRepoId?: number | null;
  kind: CiVariableKind;
  key: string;
  rawValue?: string | null;
  namespace?: string | null;
  isProtected?: boolean | null;
  isMasked?: boolean | null;
  isRaw?: boolean | null;
  isHidden?: boolean | null;
  description?: string | null;
  createdAt: string;
  updatedAt: string;
  createdBy: string;
  updatedBy: string;
}
