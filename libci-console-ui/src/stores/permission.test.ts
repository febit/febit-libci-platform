/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { beforeEach, describe, expect, it } from "vitest";
import { memberCode, roleToCode } from "@/domain/permission";
import { usePermissionStore } from "@/stores/permission";
import { asMemberCode } from "@/test-utils/member-code";
import { setupPinia } from "@/test-utils/pinia";

const C = asMemberCode;

describe("stores/permission.canInProject", () => {
  beforeEach(() => setupPinia());

  it("上下文未解析（含 :this: 且无 projectId）→ 直接 false", () => {
    const s = usePermissionStore();
    s.setCodes([C("project:this:view")]);
    expect(s.canInProject(null, C("project:this:view"))).toBe(false);
  });

  it("projectId 为 undefined 同样按未解析处理", () => {
    const s = usePermissionStore();
    s.setCodes([C("project:this:view")]);
    expect(s.canInProject(undefined, C("project:this:view"))).toBe(false);
  });

  it("集合与查询码都经 memberCode 归一，大小写不影响命中", () => {
    const s = usePermissionStore();
    s.setCodes([memberCode("PROJECT:THIS:VIEW")]);
    expect(s.canInProject(42, memberCode("Project:This:View"))).toBe(true);
  });

  it("项目上下文 + 集合含同一 this 形态 → true", () => {
    const s = usePermissionStore();
    s.setCodes([C("project:this:view")]);
    expect(s.canInProject(42, C("project:this:view"))).toBe(true);
    expect(s.canInProject(42, C("project:this:edit"))).toBe(false);
  });

  it("集合里带真实 id 的码不再命中 this 形态（形态已统一）", () => {
    const s = usePermissionStore();
    s.setCodes([C("project:42:view")]);
    expect(s.canInProject(42, C("project:this:view"))).toBe(false);
  });

  it("非项目码（perm:）按原样精确匹配", () => {
    const s = usePermissionStore();
    s.setCodes([C("perm:libci:any:admin")]);
    expect(s.canInProject(null, C("perm:libci:any:admin"))).toBe(true);
    expect(s.canInProject(null, C("perm:libci:any:basic"))).toBe(false);
  });

  it("角色码与 ProjScope 同形态", () => {
    const s = usePermissionStore();
    s.setCodes([roleToCode("OWNER")]);
    expect(s.canInProject(42, C("project:this:role:owner"))).toBe(true);
  });

  it("空集合 → false", () => {
    expect(usePermissionStore().canInProject(42, C("project:this:edit"))).toBe(false);
  });
});
