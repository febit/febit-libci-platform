/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { MemberCtx } from "@/domain/permission";
import { defineStore } from "pinia";
import { computed, onScopeDispose, ref, watch } from "vue";
import { AdminScope } from "@/domain/admin-scopes";
import { clearAllDrafts } from "@/shared/composables/useLocalDraft";
import { clearGiteaSessionState } from "@/shared/oauth/gitea";
import { clearGitLabSessionState } from "@/shared/oauth/gitlab";
import { usePermissionStore } from "@/stores/permission";
import { useRealtimeStore } from "@/stores/realtime";
import { useUserStore } from "@/stores/user";

export const AUTH_STORAGE_KEY = "libci-auth";

function containsToken(value: string): boolean {
  try {
    const parsed = JSON.parse(value) as { token?: unknown };
    return typeof parsed.token === "string" && parsed.token.length > 0;
  } catch {
    return false;
  }
}

const authStorage: Storage = {
  get length() {
    return localStorage.length;
  },
  clear() {
    localStorage.clear();
  },
  getItem(key) {
    return localStorage.getItem(key);
  },
  key(index) {
    return localStorage.key(index);
  },
  removeItem(key) {
    localStorage.removeItem(key);
  },
  setItem(key, value) {
    // Never let in-memory clearance rewrite the shared key: cross-tab logout is an explicit `logout()` only.
    if (!useAuthStore().persistEnabled || !containsToken(value)) {
      return;
    }
    localStorage.setItem(key, value);
  },
};

// An invalid timestamp is treated as unknown expiry, so NaN never reaches scheduling.
function toExpireAt(value?: number): number | null {
  return value != null && Number.isFinite(value) ? value : null;
}

export const useAuthStore = defineStore(
  "auth",
  () => {
    const token = ref<string | null>(null);
    const expireAt = ref<number | null>(null);
    // The persistence plugin writes back asynchronously, so this gate keeps explicitly removed entries out of storage.
    const persistEnabled = ref(true);
    const memberCtx = ref<MemberCtx | null>(null);
    const username = ref<string | null>(null);
    const isAdmin = computed(() => usePermissionStore().codes.has(AdminScope.PlatformAdmin));
    const canAccessAdmin = computed(
      () => isAdmin.value || usePermissionStore().codes.has(AdminScope.PlatformMaintenance),
    );
    const initialized = ref(false);

    const expired = ref(false);
    let expiryTimer: ReturnType<typeof setTimeout> | null = null;

    const MAX_TIMEOUT_MS = 2 ** 31 - 1;

    // Past the setTimeout limit, re-arm in chunks instead of expiring early.
    function armExpiry(at: number | null): void {
      if (expiryTimer != null) {
        clearTimeout(expiryTimer);
        expiryTimer = null;
      }
      const remaining = at == null ? 0 : at - Date.now();
      expired.value = at != null && remaining <= 0;
      if (at == null || expired.value) {
        return;
      }
      if (remaining > MAX_TIMEOUT_MS) {
        expiryTimer = setTimeout(() => armExpiry(at), MAX_TIMEOUT_MS);
        return;
      }
      expiryTimer = setTimeout(() => {
        expired.value = true;
      }, remaining);
    }

    watch(expireAt, at => armExpiry(at), { immediate: true, flush: "sync" });

    const isExpired = computed(() => expired.value);
    const isLoggedIn = computed(() => token.value != null && !isExpired.value);

    onScopeDispose(() => {
      if (expiryTimer != null) {
        clearTimeout(expiryTimer);
        expiryTimer = null;
      }
    });

    function setSession(t: string, ctx: MemberCtx, expireAtMs?: number, remember = false, name?: string) {
      persistEnabled.value = remember;
      token.value = t;
      expireAt.value = toExpireAt(expireAtMs);
      memberCtx.value = ctx;
      username.value = name ?? null;
    }

    function updateToken(t: string, expireAtMs?: number) {
      const changed = token.value !== t;
      token.value = t;
      expireAt.value = toExpireAt(expireAtMs);
      if (changed && token.value) {
        void useRealtimeStore().reauthenticate();
      }
    }

    function applyRemoteSession(t: string, expireAtMs?: number, name?: string | null) {
      const changed = token.value !== t;
      token.value = t;
      const at = toExpireAt(expireAtMs);
      if (at != null) {
        expireAt.value = at;
      } else if (expireAt.value != null && Date.now() >= expireAt.value) {
        // Unknown lifetime for a valid token must not be locked into expired; a later 401 catches it.
        expireAt.value = null;
      }
      // No remote expiry but the local one is still valid: keep it, or renewal scheduling stalls.
      if (name != null) {
        username.value = name;
      }
      if (changed) {
        useRealtimeStore().disconnect();
      }
    }

    function clearSession(): void {
      persistEnabled.value = false;
      useRealtimeStore().disconnect();
      useUserStore().clear();
      usePermissionStore().clear();
      token.value = null;
      expireAt.value = null;
      memberCtx.value = null;
      username.value = null;
      initialized.value = false;
      clearAllDrafts();
      clearGiteaSessionState();
      clearGitLabSessionState();
    }

    function localLogout(): void {
      clearSession();
    }

    function logout(): void {
      clearSession();
      localStorage.removeItem(AUTH_STORAGE_KEY);
    }

    return {
      token,
      expireAt,
      isExpired,
      isLoggedIn,
      memberCtx,
      username,
      isAdmin,
      canAccessAdmin,
      initialized,
      // Deliberately excluded from `pick`: the gate itself must never land in storage.
      persistEnabled,
      setSession,
      updateToken,
      applyRemoteSession,
      localLogout,
      logout,
    };
  },
  {
    persist: {
      key: AUTH_STORAGE_KEY,
      pick: ["token", "expireAt", "username"],
      storage: authStorage,
    },
  },
);
