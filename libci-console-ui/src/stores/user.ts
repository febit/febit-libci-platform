/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { AccountStatus, AccountVO } from "@/api/schema";
import { defineStore } from "pinia";
import { ref } from "vue";

export interface UserProfile {
  id?: number;
  username?: string;
  displayName?: string;
  status?: AccountStatus;
  mfaEnabled?: boolean | null;
  mfaEnrolledAt?: string | null;
  avatarRevision?: number;
  createdAt?: string;
  updatedAt?: string;
  lastLoginAt?: string | null;
  lastLoginIp?: string | null;
}

export function toUserProfile(vo: AccountVO): UserProfile {
  return {
    id: vo.id,
    username: vo.username,
    displayName: vo.displayName,
    status: vo.status,
    mfaEnabled: vo.mfaEnabled,
    mfaEnrolledAt: vo.mfaEnrolledAt,
    avatarRevision: vo.avatarRevision,
    createdAt: vo.createdAt,
    updatedAt: vo.updatedAt,
    lastLoginAt: vo.lastLoginAt,
    lastLoginIp: vo.lastLoginIp,
  };
}

export const useUserStore = defineStore("user", () => {
  const profile = ref<UserProfile | null>(null);
  const accessTokens = ref<{ id: string; name: string; lastUsedAt?: string }[]>([]);

  function setProfile(p: UserProfile) {
    profile.value = p;
  }

  function clear() {
    profile.value = null;
    accessTokens.value = [];
  }

  return {
    profile,
    accessTokens,
    setProfile,
    clear,
  };
});
