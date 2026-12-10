/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
/** Contract: `ref` is a branch, tag or sha; blank means the default branch. */
export interface GitCommitQueryForm {
  source?: "LOCAL" | "REMOTE" | null;
  ref?: string | null;
}

export interface CommitStats {
  additions?: number;
  deletions?: number;
  files?: number;
}

export interface GitCommitLiteVO {
  id?: number;
  title?: string;
  sha?: string;
  shortSha?: string;
  message?: string;
  authorName?: string;
  authorEmail?: string;
  authoredAt?: string;
  committerName?: string;
  committerEmail?: string;
  committedAt?: string;
  stats?: CommitStats;
}
