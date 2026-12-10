/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { JobAdminVO, JobVO } from "@/api/schema";

function optional<T>(value: T | null | undefined): T | undefined {
  return value ?? undefined;
}

export function toJobVO(job: JobAdminVO): JobVO {
  const jobPlan = optional(job.jobPlan);
  return {
    id: job.id,
    iid: job.iid,
    name: job.name,
    projectId: job.projectId,
    gitRepoId: job.gitRepoId,
    pipelineId: job.pipelineId,
    pipelinePlanId: job.pipelinePlanId,
    jobPlanId: job.jobPlanId,
    createdAt: job.createdAt,
    jobPlan: jobPlan ? { ...jobPlan, name: job.name ?? jobPlan.name } : undefined,
    project: optional(job.project),
    gitRepo: optional(job.gitRepo),
    pipeline: optional(job.pipeline),
    pipelinePlan: optional(job.pipelinePlan),
    latestAttempt: optional(job.latestAttempt),
  };
}
