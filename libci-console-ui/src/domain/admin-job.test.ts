/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { JobAdminVO } from "@/api/schema";
import { toJobVO } from "@/domain/admin-job";
import { describe, expect, it } from "vitest";

function buildAdmin(overrides: Partial<JobAdminVO> = {}): JobAdminVO {
  return {
    id: 1,
    iid: 2,
    name: "build",
    projectId: 3,
    gitRepoId: 4,
    pipelineId: 5,
    pipelinePlanId: 6,
    jobPlanId: 7,
    createdAt: "2026-01-01T00:00:00Z",
    jobPlan: { name: "stale", script: "echo hi" },
    project: null,
    gitRepo: undefined,
    pipeline: null,
    pipelinePlan: undefined,
    latestAttempt: null,
    ...overrides,
  } as unknown as JobAdminVO;
}

describe("domain/admin-job", () => {
  it("normalizes nullable relations; jobPlan keeps overridden name", () => {
    const admin = buildAdmin();
    const vo = toJobVO(admin);

    expect(vo.jobPlan).toEqual({ name: "build", script: "echo hi" });
    expect(vo.project).toBeUndefined();
    expect(vo.gitRepo).toBeUndefined();
    expect(vo.pipeline).toBeUndefined();
    expect(vo.pipelinePlan).toBeUndefined();
    expect(vo.latestAttempt).toBeUndefined();
  });

  it("keeps input admin VO unchanged", () => {
    const admin = buildAdmin({ jobPlan: { name: "original" } });
    toJobVO(admin);
    expect(admin.jobPlan).toEqual({ name: "original" });
  });

  it("missing jobPlan stays undefined", () => {
    expect(toJobVO(buildAdmin({ jobPlan: null })).jobPlan).toBeUndefined();
  });
});
