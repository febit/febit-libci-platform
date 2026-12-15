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

describe("stores/admin admin gating contract", () => {
  beforeEach(() => {
    setupPinia();
  });

  it("outside admin mode -> can always false", () => {
    const admin = useAdminStore();
    expect(admin.can("admin:access.manage" as never)).toBe(false);
  });

  it("in admin mode -> only admin: codes pass", () => {
    const admin = useAdminStore();
    admin.enter();
    expect(admin.can("admin:access.manage" as never)).toBe(true);
    expect(admin.can("access.manage" as never)).toBe(false);
    expect(admin.can("perm:foo" as never)).toBe(false);
  });

  it("admin-only codes pass for Admin, not Maintenance", () => {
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

  it("leave resets entered", () => {
    const admin = useAdminStore();
    admin.enter();
    expect(admin.can("admin:x" as never)).toBe(true);

    admin.leave();
    expect(admin.can("admin:x" as never)).toBe(false);
  });
});
