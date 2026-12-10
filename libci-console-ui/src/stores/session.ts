/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { defineStore } from "pinia";
import { onScopeDispose, ref, watch } from "vue";
import { AuthApi } from "@/api";
import type { AppError } from "@/shared/contract";
import { logger } from "@/shared/utils/logger";
import { AUTH_STORAGE_KEY, useAuthStore } from "@/stores/auth";

const RENEW_MIN_DELAY_MS = 1_000;

let sessionAdopted: (() => void) | null = null;

export function setSessionAdoptedHook(hook: (() => void) | null): void {
  sessionAdopted = hook;
}

const RENEW_RETRY_MS = 30_000;
const RENEW_RETRY_MAX_MS = 5 * 60_000;

interface RemoteSession {
  token: string;
  expireAt?: number;
  username: string | null;
}

// Only failures that judge the token itself (401 / expired / revoked) end the session; 429 / 5xx / network retry.
function shouldRetryRenewal(err: unknown): boolean {
  if (typeof err !== "object" || err == null) {
    return true;
  }
  const e = err as AppError;
  if (e.code === "RATE_LIMITED" || e.httpStatus === 429) {
    return true;
  }
  if (e.code === "AUTH_EXPIRED" || e.code === "UNAUTHORIZED" || e.httpStatus === 401) {
    return false;
  }
  if (e.domain === "permission" || e.domain === "business" || e.domain === "validation") {
    // Business / permission answers (account revoked, not found) are final: retrying cannot help.
    return false;
  }
  return true;
}

export const useSessionStore = defineStore("session", () => {
  const auth = useAuthStore();
  const renewing = ref(false);
  let timer: ReturnType<typeof setTimeout> | null = null;
  let retryAttempt = 0;

  function clearTimer(): void {
    if (timer != null) {
      clearTimeout(timer);
      timer = null;
    }
  }

  function scheduleRetry(): void {
    clearTimer();
    if (!auth.isLoggedIn) {
      return;
    }
    // Exponential backoff: a rate-limited or offline server must not be retried at the same fixed cadence.
    const delay = Math.min(RENEW_RETRY_MS * 2 ** retryAttempt, RENEW_RETRY_MAX_MS);
    retryAttempt += 1;
    timer = setTimeout(() => void renew(), delay);
  }

  function schedule(): void {
    clearTimer();
    // A scheduled renewal (or a successful one that updated the token) resets the backoff.
    retryAttempt = 0;
    const expireAt = auth.expireAt;
    if (auth.token == null || expireAt == null) {
      return;
    }
    const remaining = expireAt - Date.now();
    if (!Number.isFinite(remaining) || remaining <= 0) {
      return;
    }
    // Renew at half the remaining lifetime (slack for latency / clock drift); the floor prevents tight loops.
    timer = setTimeout(() => void renew(), Math.max(Math.ceil(remaining / 2), RENEW_MIN_DELAY_MS));
  }

  async function renew(): Promise<void> {
    if (renewing.value) {
      return;
    }
    if (!auth.isLoggedIn) {
      // Expired within the renewal window (sleep / offline): log out rather than stay on a dead session.
      if (auth.token != null) {
        auth.logout();
      }
      return;
    }
    const requestedToken = auth.token;
    renewing.value = true;
    try {
      const res = await AuthApi.renewToken();
      if (auth.token !== requestedToken) {
        logger.debug("session", "Renewal result is stale, dropping it");
        return;
      }
      const expireAtMs = res.expireAt == null ? Number.NaN : Date.parse(res.expireAt);
      if (res.token == null || !Number.isFinite(expireAtMs)) {
        logger.warn("session", "Session renewal response is incomplete", {
          hasToken: res.token != null,
          expireAt: res.expireAt,
        });
        scheduleRetry();
        return;
      }
      auth.updateToken(res.token, expireAtMs);
      logger.debug("session", "Session renewed", { expireAt: res.expireAt });
      schedule();
    } catch (e) {
      logger.warn("session", "Session renewal failed", e);
      if (shouldRetryRenewal(e)) {
        scheduleRetry();
      } else {
        // The token itself was rejected (or the account is gone): log out instead of a zombie logged-in state.
        auth.logout();
      }
    } finally {
      renewing.value = false;
    }
  }

  watch([() => auth.token, () => auth.expireAt], schedule, { immediate: true });

  function parseRemote(raw: string): RemoteSession | null {
    try {
      const value = JSON.parse(raw) as { token?: unknown; expireAt?: unknown; username?: unknown };
      if (typeof value.token !== "string" || value.token.length === 0) {
        return null;
      }
      return {
        token: value.token,
        expireAt: typeof value.expireAt === "number" ? value.expireAt : undefined,
        username: typeof value.username === "string" ? value.username : null,
      };
    } catch {
      return null;
    }
  }

  function syncFromStorage(raw: string | null): void {
    if (raw == null) {
      // Another tab logged out: mirror it.
      if (auth.token != null) {
        auth.localLogout();
      }
      return;
    }
    const remote = parseRemote(raw);
    if (remote == null || remote.token === auth.token) {
      return;
    }
    if (remote.username != null && auth.username != null && remote.username !== auth.username) {
      // Another tab switched accounts: drop this tab's snapshot without deleting the key the new account just wrote.
      auth.localLogout();
      return;
    }
    auth.applyRemoteSession(remote.token, remote.expireAt, remote.username);
    sessionAdopted?.();
  }

  function onStorage(event: StorageEvent): void {
    // A null key means another tab called localStorage.clear().
    if (event.key != null && event.key !== AUTH_STORAGE_KEY) {
      return;
    }
    syncFromStorage(event.newValue);
  }

  window.addEventListener("storage", onStorage);
  onScopeDispose(() => window.removeEventListener("storage", onStorage));

  return { renewing, renew };
});
