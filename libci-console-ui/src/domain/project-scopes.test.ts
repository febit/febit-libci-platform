/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { describe, expect, it } from "vitest";

import { ProjScope } from "@/domain/project-scopes";

describe("domain/project-scopes.ProjScope", () => {
  it("scope codes join as project:this:<value>", () => {
    expect(ProjScope.View).toBe("project:this:view");
    expect(ProjScope.ManageMembers).toBe("project:this:manage_members");
    expect(ProjScope.ManageSettings).toBe("project:this:manage_settings");
    expect(ProjScope.ManageVariables).toBe("project:this:manage_variables");
    expect(ProjScope.Delete).toBe("project:this:delete");
    expect(ProjScope.GitRepoView).toBe("project:this:git_repo:view");
    expect(ProjScope.GitRepoEditCiSettings).toBe("project:this:git_repo:edit_ci_settings");
    expect(ProjScope.GitRepoManageVars).toBe("project:this:git_repo:manage_vars");
    expect(ProjScope.GitRepoTriggerPipeline).toBe("project:this:git_repo:trigger_pipeline");
    expect(ProjScope.GitRepoManageIntegration).toBe("project:this:git_repo:manage_integration");
    expect(ProjScope.PipelineView).toBe("project:this:pipeline:view");
    expect(ProjScope.PipelineTrigger).toBe("project:this:pipeline:trigger");
    expect(ProjScope.PipelineManage).toBe("project:this:pipeline:manage");
    expect(ProjScope.JobView).toBe("project:this:job:view");
    expect(ProjScope.JobControl).toBe("project:this:job:control");
    expect(ProjScope.RunnerView).toBe("project:this:runner:view");
    expect(ProjScope.RunnerManage).toBe("project:this:runner:manage");
    expect(ProjScope.RoleViewer).toBe("project:this:role:viewer");
    expect(ProjScope.RoleDeveloper).toBe("project:this:role:developer");
    expect(ProjScope.RoleMaintainer).toBe("project:this:role:maintainer");
    expect(ProjScope.RoleOwner).toBe("project:this:role:owner");
  });
});
