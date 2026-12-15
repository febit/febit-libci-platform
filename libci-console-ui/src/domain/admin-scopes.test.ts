/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { describe, expect, it } from "vitest";
import { AdminScope } from "@/domain/admin-scopes";
import { adminCode, memberCode } from "@/domain/permission";

describe("domain/admin-scopes (platform admin scope constants)", () => {
  it("each code matches its memberCode / adminCode literal", () => {
    expect(AdminScope.PlatformBasic).toBe(memberCode("perm:libci:any:basic"));
    expect(AdminScope.PlatformAdmin).toBe(memberCode("perm:libci:any:admin"));
    expect(AdminScope.PlatformMaintenance).toBe(memberCode("perm:libci:any:maintenance"));
    expect(AdminScope.PlatformAdminOnly).toBe(adminCode("admin:platform:admin-only"));
    expect(AdminScope.GitInstancesManage).toBe(adminCode("admin:git-instances:manage"));
    expect(AdminScope.GitInstancesUpdate).toBe(adminCode("admin:git-instances:update"));
    expect(AdminScope.RunnersCreate).toBe(adminCode("admin:runners:create"));
    expect(AdminScope.RunnersManage).toBe(adminCode("admin:runners:manage"));
    expect(AdminScope.RunnersDelete).toBe(adminCode("admin:runners:delete"));
    expect(AdminScope.RunnersToken).toBe(adminCode("admin:runners:token"));
    expect(AdminScope.SysVarsCreate).toBe(adminCode("admin:sys-vars:create"));
    expect(AdminScope.SysVarsUpdate).toBe(adminCode("admin:sys-vars:update"));
    expect(AdminScope.SysVarsDelete).toBe(adminCode("admin:sys-vars:delete"));
    expect(AdminScope.SysVarsReveal).toBe(adminCode("admin:sys-vars:reveal"));
  });

  it("no code is empty", () => {
    for (const code of Object.values(AdminScope)) {
      expect(typeof code).toBe("string");
      expect(code.length).toBeGreaterThan(0);
    }
  });

  it("member and admin codes use separate namespaces: perm: vs admin:", () => {
    expect(AdminScope.PlatformBasic.startsWith("perm:")).toBe(true);
    expect(AdminScope.GitInstancesManage.startsWith("admin:")).toBe(true);
  });
});
