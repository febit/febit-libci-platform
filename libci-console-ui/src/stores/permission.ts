/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { ProjectRole } from "@/api/schema";
import type { MemberCode } from "@/domain/permission";
import { defineStore } from "pinia";
import { ref } from "vue";

interface RoleGradient {
  domain: "project";
  scopeId: string;
  role: ProjectRole;
}

const ROLE_ORDER: Record<RoleGradient["role"], number> = {
  VIEWER: 0,
  DEVELOPER: 1,
  MAINTAINER: 2,
  OWNER: 3,
};

export const usePermissionStore = defineStore("permission", () => {
  const codes = ref<Set<MemberCode>>(new Set());
  const roleGradient = ref<RoleGradient | null>(null);
  const readonly = ref(false);

  function setCodes(next: Iterable<MemberCode>) {
    codes.value = new Set(next);
  }

  function setRoleGradient(g: RoleGradient | null) {
    roleGradient.value = g;
  }

  function setReadonly(v: boolean) {
    readonly.value = v;
  }

  function can(code: MemberCode): boolean {
    if (readonly.value) {
      return false;
    }
    return codes.value.has(code);
  }

  // Every project code is written in the `project:this:` namespace, so a project-scoped code is unusable until
  // the route resolves a project; non-project codes (`perm:*`, `admin:*`) match as-is.
  function canInProject(projectId: number | string | null | undefined, code: MemberCode): boolean {
    if (code.includes(":this:") && projectId == null) {
      return false;
    }
    return can(code);
  }

  function canAny(cs: MemberCode[]): boolean {
    return cs.some(can);
  }

  function canAll(cs: MemberCode[]): boolean {
    return cs.every(can);
  }

  function gradientOf(domain: RoleGradient["domain"], scopeId: string): RoleGradient | null {
    return roleGradient.value?.domain === domain && roleGradient.value?.scopeId === scopeId ? roleGradient.value : null;
  }

  function roleIs(domain: RoleGradient["domain"], scopeId: string, role: RoleGradient["role"]): boolean {
    return gradientOf(domain, scopeId)?.role === role;
  }

  function roleAtLeast(domain: RoleGradient["domain"], scopeId: string, minRole: RoleGradient["role"]): boolean {
    const g = gradientOf(domain, scopeId);
    if (!g) {
      return false;
    }
    return ROLE_ORDER[g.role] >= ROLE_ORDER[minRole];
  }

  function clear() {
    codes.value = new Set();
    roleGradient.value = null;
    readonly.value = false;
  }

  return {
    codes,
    roleGradient,
    readonly,
    setCodes,
    setRoleGradient,
    setReadonly,
    can,
    canInProject,
    canAny,
    canAll,
    roleIs,
    roleAtLeast,
    clear,
  };
});
