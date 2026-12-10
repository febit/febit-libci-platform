/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { MemberCode } from "@/domain/permission";
import { memberCode } from "@/domain/permission";

/** Contract: values must match the backend Access enum and devkit/permissionCatalog — never invent one. */
export const ProjScope = {
  View: memberCode("project:this:view"),
  ManageMembers: memberCode("project:this:manage_members"),
  ManageSettings: memberCode("project:this:manage_settings"),
  ManageVariables: memberCode("project:this:manage_variables"),
  Delete: memberCode("project:this:delete"),
  GitRepoView: memberCode("project:this:git_repo:view"),
  GitRepoEditCiSettings: memberCode("project:this:git_repo:edit_ci_settings"),
  GitRepoManageVars: memberCode("project:this:git_repo:manage_vars"),
  GitRepoTriggerPipeline: memberCode("project:this:git_repo:trigger_pipeline"),
  GitRepoManageIntegration: memberCode("project:this:git_repo:manage_integration"),
  PipelineView: memberCode("project:this:pipeline:view"),
  PipelineTrigger: memberCode("project:this:pipeline:trigger"),
  PipelineManage: memberCode("project:this:pipeline:manage"),
  JobView: memberCode("project:this:job:view"),
  JobControl: memberCode("project:this:job:control"),
  RunnerView: memberCode("project:this:runner:view"),
  RunnerManage: memberCode("project:this:runner:manage"),
  RoleViewer: memberCode("project:this:role:viewer"),
  RoleDeveloper: memberCode("project:this:role:developer"),
  RoleMaintainer: memberCode("project:this:role:maintainer"),
  RoleOwner: memberCode("project:this:role:owner"),
} as const satisfies Record<string, MemberCode>;
