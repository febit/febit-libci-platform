/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { describe, expect, it } from "vitest";
import { AdminScope } from "@/domain/admin-scopes";
import { adminCode, memberCode } from "@/domain/permission";

describe("domain/admin-scopes（平台管理权限码常量表）", () => {
  it("各码等于对应 memberCode / adminCode 字面量（集中表与构建器保持同步）", () => {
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

  it("无任何码为空（防字面量漏填导致权限静默失效）", () => {
    for (const code of Object.values(AdminScope)) {
      expect(typeof code).toBe("string");
      expect(code.length).toBeGreaterThan(0);
    }
  });

  it("成员态与管理态命名空间区分（member 走 perm:，admin 走 admin:）", () => {
    expect(AdminScope.PlatformBasic.startsWith("perm:")).toBe(true);
    expect(AdminScope.GitInstancesManage.startsWith("admin:")).toBe(true);
  });
});
