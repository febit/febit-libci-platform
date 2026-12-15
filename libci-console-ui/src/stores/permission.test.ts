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

  it("unresolved context with :this: -> false", () => {
    const s = usePermissionStore();
    s.setCodes([C("project:this:view")]);
    expect(s.canInProject(null, C("project:this:view"))).toBe(false);
  });

  it("undefined projectId treated as unresolved", () => {
    const s = usePermissionStore();
    s.setCodes([C("project:this:view")]);
    expect(s.canInProject(undefined, C("project:this:view"))).toBe(false);
  });

  it("memberCode normalization makes case irrelevant", () => {
    const s = usePermissionStore();
    s.setCodes([memberCode("PROJECT:THIS:VIEW")]);
    expect(s.canInProject(42, memberCode("Project:This:View"))).toBe(true);
  });

  it("project context + matching this code -> true", () => {
    const s = usePermissionStore();
    s.setCodes([C("project:this:view")]);
    expect(s.canInProject(42, C("project:this:view"))).toBe(true);
    expect(s.canInProject(42, C("project:this:edit"))).toBe(false);
  });

  it("real-id code does not match this form", () => {
    const s = usePermissionStore();
    s.setCodes([C("project:42:view")]);
    expect(s.canInProject(42, C("project:this:view"))).toBe(false);
  });

  it("non-project perm: codes match exactly", () => {
    const s = usePermissionStore();
    s.setCodes([C("perm:libci:any:admin")]);
    expect(s.canInProject(null, C("perm:libci:any:admin"))).toBe(true);
    expect(s.canInProject(null, C("perm:libci:any:basic"))).toBe(false);
  });

  it("role code matches ProjScope form", () => {
    const s = usePermissionStore();
    s.setCodes([roleToCode("OWNER")]);
    expect(s.canInProject(42, C("project:this:role:owner"))).toBe(true);
  });

  it("empty set -> false", () => {
    expect(usePermissionStore().canInProject(42, C("project:this:edit"))).toBe(false);
  });
});
