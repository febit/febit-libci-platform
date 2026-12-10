/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { AdminCode, PermissionCode } from "@/domain/permission";
import { adminCode, memberCode } from "@/domain/permission";

/** `perm:*` entries are real backend permission codes; `admin:*` entries are frontend-only ("inside the admin area") and must not be treated as permission codes. */
export const AdminScope = {
  PlatformBasic: memberCode("perm:libci:any:basic"),
  PlatformAdmin: memberCode("perm:libci:any:admin"),
  PlatformMaintenance: memberCode("perm:libci:any:maintenance"),
  PlatformAdminOnly: adminCode("admin:platform:admin-only"),
  GitInstancesManage: adminCode("admin:git-instances:manage"),
  GitInstancesUpdate: adminCode("admin:git-instances:update"),
  GitInstancesCreate: adminCode("admin:git-instances:create"),
  RunnersCreate: adminCode("admin:runners:create"),
  RunnersManage: adminCode("admin:runners:manage"),
  RunnersDelete: adminCode("admin:runners:delete"),
  RunnersToken: adminCode("admin:runners:token"),
  SysVarsCreate: adminCode("admin:sys-vars:create"),
  SysVarsUpdate: adminCode("admin:sys-vars:update"),
  SysVarsDelete: adminCode("admin:sys-vars:delete"),
  SysVarsReveal: adminCode("admin:sys-vars:reveal"),
} as const satisfies Record<string, PermissionCode>;

/** Codes whose UI must stay hidden from Maintenance; backend keeps these endpoints Admin-only. */
export const ADMIN_ONLY_CODES: ReadonlySet<AdminCode> = new Set([
  AdminScope.PlatformAdminOnly,
  AdminScope.RunnersDelete,
]);
