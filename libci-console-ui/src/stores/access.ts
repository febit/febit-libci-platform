/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { defineStore } from "pinia";
import { adminCode, memberCode } from "@/domain/permission";
import { useAdminStore } from "@/stores/admin";
import { usePermissionStore } from "@/stores/permission";
import { useProjectStore } from "@/stores/project";

export const useAccessStore = defineStore("access", () => {
  function can(code: string): boolean {
    if (code.startsWith("admin:")) {
      return useAdminStore().can(adminCode(code));
    }
    const projectStore = useProjectStore();
    return usePermissionStore().canInProject(projectStore.projectId, memberCode(code));
  }

  return { can };
});
