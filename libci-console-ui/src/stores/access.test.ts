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

describe("stores/access 权限分派契约", () => {
  beforeEach(() => {
    setupPinia();
  });

  it("admin: 前缀且无 admin 模式 → 一律 false（admin 码不泄漏到通用权限集）", () => {
    const access = useAccessStore();
    usePermissionStore().setCodes([c("admin:access.manage")]);
    expect(access.can("admin:access.manage")).toBe(false);
  });

  it("admin: 前缀且已进入 admin 模式 → 命中（任意 admin: 码）", () => {
    const access = useAccessStore();
    useAdminStore().enter();
    expect(access.can("admin:access.manage")).toBe(true);
    expect(access.can("admin:x")).toBe(true);
  });

  it("非 admin 前缀、项目已解析 → 路由到项目权限集（this 形态精确匹配）", () => {
    const access = useAccessStore();
    useProjectStore().initFromRoute(brief(42));
    usePermissionStore().setCodes([c("project:this:view")]);
    expect(access.can("project:this:view")).toBe(true);
    expect(access.can("project:this:edit")).toBe(false);
  });

  it("非 admin 前缀、项目未进入 → 回退通用权限集", () => {
    const access = useAccessStore();
    usePermissionStore().setCodes([c("perm:foo")]);
    expect(access.can("perm:foo")).toBe(true);
    expect(access.can("perm:bar")).toBe(false);
  });

  it("非 admin 前缀、项目未进入且码为 project:this:* → 拒绝（fail-closed）", () => {
    // Without a projectId, `project:this:` has no referent: letting it through would be privilege escalation.
    const access = useAccessStore();
    usePermissionStore().setCodes([c("project:this:view")]);
    expect(access.can("project:this:view")).toBe(false);
  });
});
