/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { UserApi } from "@/api";
import { toMemberCodes } from "@/domain/permission";
import { logger } from "@/shared/utils/logger";
import { useAuthStore } from "@/stores/auth";
import { usePermissionStore } from "@/stores/permission";
import { useRealtimeStore } from "@/stores/realtime";
import { useSessionStore } from "@/stores/session";
import { toUserProfile, useUserStore } from "@/stores/user";

// Rejects when the backend does not accept the token; the caller decides (sign-in rolls back, restore tolerates).
export async function loadSessionContext(expectedToken: string | null = useAuthStore().token): Promise<void> {
  const auth = useAuthStore();
  const user = useUserStore();
  const permission = usePermissionStore();
  useSessionStore();
  const owned = () => auth.token === expectedToken && auth.isLoggedIn;
  const [perms, profile] = await Promise.allSettled([UserApi.permissions(), UserApi.me()]);
  if (perms.status === "fulfilled" && owned()) {
    permission.setCodes([...permission.codes, ...toMemberCodes(perms.value)]);
  }
  if (profile.status === "fulfilled" && owned()) {
    user.setProfile(toUserProfile(profile.value));
  }
  const failed = [perms, profile].find(result => result.status === "rejected");
  if (failed) {
    throw (failed as PromiseRejectedResult).reason;
  }
  if (owned()) {
    auth.initialized = true;
  }
}

// A realtime connection failure must never block an otherwise usable session.
export function connectRealtime(): void {
  try {
    useRealtimeStore().connect();
  } catch (e) {
    logger.warn("session", "Realtime connection failed", e);
  }
}

let inFlight: { token: string | null; promise: Promise<void> } | null = null;

// A restored session must not be dropped when the context request fails: the next 401 catches a truly dead one.
export function bootstrapSession(): Promise<void> {
  const token = useAuthStore().token;
  if (inFlight?.token === token) {
    return inFlight.promise;
  }
  const promise = (async () => {
    try {
      await loadSessionContext(token);
    } catch (e) {
      logger.warn("session", "Session bootstrap failed", e);
    }
    if (useAuthStore().token === token) {
      connectRealtime();
    }
  })().finally(() => {
    if (inFlight?.promise === promise) {
      inFlight = null;
    }
  });
  inFlight = { token, promise };
  return promise;
}
