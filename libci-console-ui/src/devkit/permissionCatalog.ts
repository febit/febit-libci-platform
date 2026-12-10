/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { MemberCode } from "@/domain/permission";
import { memberCode } from "@/domain/permission";

export const PERMISSION_CATALOG: MemberCode[] = [
  memberCode("perm:libci:any:basic"),
  memberCode("perm:libci:any:admin"),
  memberCode("perm:libci:any:maintenance"),

  memberCode("project:this:view"),
  memberCode("project:this:manage_members"),
  memberCode("project:this:manage_settings"),
  memberCode("project:this:manage_variables"),
  memberCode("project:this:delete"),
  memberCode("project:this:git_repo:view"),
  memberCode("project:this:git_repo:edit_ci_settings"),
  memberCode("project:this:git_repo:manage_vars"),
  memberCode("project:this:git_repo:trigger_pipeline"),
  memberCode("project:this:git_repo:manage_integration"),
  memberCode("project:this:pipeline_plan:view"),
  memberCode("project:this:pipeline:view"),
  memberCode("project:this:pipeline:trigger"),
  memberCode("project:this:pipeline:manage"),
  memberCode("project:this:job:view"),
  memberCode("project:this:job:control"),
  memberCode("project:this:runner:view"),
  memberCode("project:this:runner:manage"),
  memberCode("project:this:role:viewer"),
  memberCode("project:this:role:developer"),
  memberCode("project:this:role:maintainer"),
  memberCode("project:this:role:owner"),
];
