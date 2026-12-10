/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { AdminScope } from "@/domain/admin-scopes";
import { beforeEach, describe, expect, it } from "vitest";
import { useAdminStore } from "@/stores/admin";
import { usePermissionStore } from "@/stores/permission";
import { setupPinia } from "@/test-utils/pinia";

describe("stores/admin 管理员门控契约", () => {
  beforeEach(() => {
    setupPinia();
  });

  it("未进入 admin 区 → can 一律 false", () => {
    const admin = useAdminStore();
    expect(admin.can("admin:access.manage" as never)).toBe(false);
  });

  it("进入后：仅 admin: 前缀的 code 放行，非 admin 前缀一律 false", () => {
    const admin = useAdminStore();
    admin.enter();
    expect(admin.can("admin:access.manage" as never)).toBe(true);
    expect(admin.can("access.manage" as never)).toBe(false);
    expect(admin.can("perm:foo" as never)).toBe(false);
  });

  it("admin-only 码仅真 Admin 放行，Maintenance 拒绝", () => {
    const admin = useAdminStore();
    const permission = usePermissionStore();
    admin.enter();
    permission.setCodes([AdminScope.PlatformMaintenance]);
    expect(admin.can(AdminScope.PlatformAdminOnly)).toBe(false);
    expect(admin.can(AdminScope.RunnersDelete)).toBe(false);

    permission.setCodes([AdminScope.PlatformAdmin]);
    expect(admin.can(AdminScope.PlatformAdminOnly)).toBe(true);
    expect(admin.can(AdminScope.RunnersDelete)).toBe(true);
  });

  it("leave 复位 entered", () => {
    const admin = useAdminStore();
    admin.enter();
    expect(admin.can("admin:x" as never)).toBe(true);

    admin.leave();
    expect(admin.can("admin:x" as never)).toBe(false);
  });
});
