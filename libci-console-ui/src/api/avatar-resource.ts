/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { AvatarApplied } from "@/api/avatar-endpoints";
import { AVATAR_ENDPOINTS } from "@/api/avatar-endpoints";
import type { AvatarCrop, AvatarKind } from "@/api/schema/avatar";
import { avatarUrl } from "@/api/avatar";
import { buildAuthHeaders } from "@/api/client";
import { logger } from "@/shared/utils/logger";

export type { AvatarApplied } from "@/api/avatar-endpoints";

// Avatars load as blob URLs; every cached object URL must be revoked on eviction.
const avatarSrcCache = new Map<string, string>();
const avatarSrcInflight = new Map<string, Promise<string | undefined>>();
const AVATAR_CACHE_LIMIT = 256;

async function doLoadAvatarSrc(url: string): Promise<string | undefined> {
  let resp: Response;
  try {
    resp = await fetch(url, { headers: buildAuthHeaders() });
  } catch (e) {
    logger.warn("avatar", "Failed to fetch avatar image", { url }, e);
    return undefined;
  }
  if (!resp.ok) {
    logger.warn("avatar", "Avatar request returned a non-OK status", { url, status: resp.status });
    return undefined;
  }
  // A rejected blob() would surface as an unhandled rejection through the inflight cleanup.
  const blob = await resp.blob().catch(e => {
    logger.warn("avatar", "Failed to read avatar response body as a blob", { url }, e);
    return undefined;
  });
  if (!blob) {
    return undefined;
  }
  if (avatarSrcCache.size >= AVATAR_CACHE_LIMIT) {
    const eldestUrl = avatarSrcCache.keys().next().value;
    const eldestObj = eldestUrl != null ? avatarSrcCache.get(eldestUrl) : undefined;
    if (eldestUrl != null) {
      avatarSrcCache.delete(eldestUrl);
    }
    if (eldestObj) {
      URL.revokeObjectURL(eldestObj);
    }
  }
  const objectUrl = URL.createObjectURL(blob);
  avatarSrcCache.set(url, objectUrl);
  return objectUrl;
}

export function loadAvatarSrc(
  kind: AvatarKind,
  id: number,
  version: number | undefined,
  size: 64 | 256,
): Promise<string | undefined> {
  const url = avatarUrl(kind, id, version, size);
  const cached = avatarSrcCache.get(url);
  if (cached) {
    return Promise.resolve(cached);
  }
  let pending = avatarSrcInflight.get(url);
  if (!pending) {
    pending = doLoadAvatarSrc(url);
    avatarSrcInflight.set(url, pending);
    void pending.finally(() => avatarSrcInflight.delete(url));
  }
  return pending;
}

export function applyAvatar(kind: AvatarKind, id: number, crop: AvatarCrop): Promise<AvatarApplied> {
  return AVATAR_ENDPOINTS[kind].set(id, crop);
}

export function removeAvatar(kind: AvatarKind, id: number): Promise<void> {
  return AVATAR_ENDPOINTS[kind].remove(id);
}

export function hasAvatar(version?: number | null): boolean {
  return (version ?? 0) > 0;
}

export function avatarTier(displaySize: number): 64 | 256 {
  return displaySize >= 128 ? 256 : 64;
}
