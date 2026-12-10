/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { GitCommitLiteVO } from "./git-commit";

export interface GitRefListQuery {
  limit?: number;
}

export interface GitRefQueryForm {
  source?: GitDataSource;
  kind?: GitRefKind;
  q?: string | null;
}

export interface GitRefListVO {
  source: GitDataSource;
  rows: GitRefVO[];
}

export interface GitRefVO {
  id?: number;
  projectId?: number;
  kind?: GitRefKind;
  name?: string;
  commitSha?: string;
  commitTitle?: string;
  committedAt?: string;
  lastSeenAt?: string;
  repoId?: number;
  createdAt?: string;
  updatedAt?: string | null;
  commit?: GitCommitLiteVO;
}

/** Persisted `git_ref.kind`: only branches and tags are archived. */
export type GitRefKind = "BRANCH" | "TAG";

/** Where a ref list is read from; the backend resolves availability. */
export type GitDataSource = "LOCAL" | "REMOTE";

/** What the user typed into a ref field: a ref name or a bare commit sha. */
export type RefInputKind = GitRefKind | "COMMIT";
