/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { CommitStats, PipelineStatus, PipelineVO } from "@/api/schema";
import { SHORT_SHA_LENGTH } from "./git-commit";

export interface CommitRun {
  pipelineId: number;
  key: string;
  gitRepoId: string;
  status?: PipelineStatus;
  sha?: string;
  commitSha?: string;
  ref?: string;
  title: string;
  author?: string;
  time?: string;
  stats?: CommitStats;
  count: number;
}

/** Collapses builds by (gitRepoId, sha) and keeps the first one; reruns are only counted, never listed. */
export function mergeCommitRuns(pipelines: PipelineVO[]): CommitRun[] {
  const runs = new Map<string, CommitRun>();
  for (const pipeline of pipelines) {
    const plan = pipeline.plan;
    const commit = plan?.gitCommit;
    const pipelineId = pipeline.id;
    if (!plan?.commitSha || !plan.gitRepoId || !commit || pipelineId == null) {
      continue;
    }
    const key = `${plan.gitRepoId}:${plan.commitSha}`;
    const existing = runs.get(key);
    if (existing) {
      existing.count += 1;
      continue;
    }
    runs.set(key, {
      pipelineId,
      key,
      gitRepoId: String(plan.gitRepoId),
      status: pipeline.status,
      sha: commit.shortSha ?? plan.commitSha.slice(0, SHORT_SHA_LENGTH),
      commitSha: plan.commitSha,
      ref: plan.ref,
      title: commit.title ?? plan.commitTitle ?? plan.name ?? "—",
      author: commit.authorName ?? pipeline.triggeredByName ?? pipeline.triggeredBy,
      time: commit.committedAt ?? commit.authoredAt ?? pipeline.createdAt,
      stats: commit.stats,
      count: 1,
    });
  }
  return [...runs.values()];
}

export function commitRunStatusBySha(pipelines: PipelineVO[]): Map<string, PipelineStatus> {
  const statuses = new Map<string, PipelineStatus>();
  for (const run of mergeCommitRuns(pipelines)) {
    if (run.commitSha && run.status) {
      statuses.set(run.commitSha, run.status);
    }
  }
  return statuses;
}
