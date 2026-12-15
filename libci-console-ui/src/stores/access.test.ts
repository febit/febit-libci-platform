/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { ProjectVO } from "@/api/schema";
import type { MemberCode } from "@/domain/permission";
import { beforeEach, describe, expect, it } from "vitest";
import { useAccessStore } from "@/stores/access";
import { useAdminStore } from "@/stores/admin";
import { usePermissionStore } from "@/stores/permission";
import { useProjectStore } from "@/stores/project";
import { setupPinia } from "@/test-utils/pinia";

const c = (s: string) => s as MemberCode;

function brief(id: number): ProjectVO {
  return { id, spaceId: 1, fullPath: `space/p${id}`, name: `P${id}` } as ProjectVO;
}

describe("stores/access permission dispatch contract", () => {
  beforeEach(() => {
    setupPinia();
  });

  it("admin: prefix without admin mode -> false", () => {
    const access = useAccessStore();
    usePermissionStore().setCodes([c("admin:access.manage")]);
    expect(access.can("admin:access.manage")).toBe(false);
  });

  it("admin: prefix in admin mode -> matches", () => {
    const access = useAccessStore();
    useAdminStore().enter();
    expect(access.can("admin:access.manage")).toBe(true);
    expect(access.can("admin:x")).toBe(true);
  });

  it("non-admin prefix with resolved project -> routes to project codes", () => {
    const access = useAccessStore();
    useProjectStore().initFromRoute(brief(42));
    usePermissionStore().setCodes([c("project:this:view")]);
    expect(access.can("project:this:view")).toBe(true);
    expect(access.can("project:this:edit")).toBe(false);
  });

  it("non-admin prefix without project -> falls back to general codes", () => {
    const access = useAccessStore();
    usePermissionStore().setCodes([c("perm:foo")]);
    expect(access.can("perm:foo")).toBe(true);
    expect(access.can("perm:bar")).toBe(false);
  });

  it("non-admin prefix without project and project:this:* -> denied", () => {
    // Without a projectId, `project:this:` has no referent: letting it through would be privilege escalation.
    const access = useAccessStore();
    usePermissionStore().setCodes([c("project:this:view")]);
    expect(access.can("project:this:view")).toBe(false);
  });
});
