/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { ADMIN_ONLY_CODES } from "@/domain/admin-scopes";
import type { AdminCode } from "@/domain/permission";
import { defineStore } from "pinia";

import { ref } from "vue";

import { useAuthStore } from "@/stores/auth";

export const useAdminStore = defineStore("admin", () => {
  const entered = ref(false);

  function enter() {
    entered.value = true;
  }

  function leave() {
    entered.value = false;
  }

  function can(code: AdminCode): boolean {
    if (!entered.value) {
      return false;
    }
    if (ADMIN_ONLY_CODES.has(code)) {
      return useAuthStore().isAdmin;
    }
    return String(code).startsWith("admin:");
  }

  return {
    entered,
    enter,
    leave,
    can,
  };
});
