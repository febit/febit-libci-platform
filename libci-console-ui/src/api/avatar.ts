/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { AvatarKind, AvatarMetaInfo, AvatarUploadResult } from "@/api/schema/avatar";
import type { ApiEnvelope } from "@/shared/contract";
import { AVATAR_ENDPOINTS } from "@/api/avatar-endpoints";
import { buildAuthHeaders, signOut } from "@/api/client";
import { getAxiosInstance } from "@/shared/http/client";
import { httpErrorMeta, toAppError, unwrap } from "@/shared/http/error";
import i18n from "@/shared/i18n";

export function avatarUrl(kind: AvatarKind, id: number, version: number | undefined, size: 64 | 256 = 64): string {
  return `${AVATAR_ENDPOINTS[kind].derived(id)}?rev=${version ?? 0}&size=${size}`;
}

export async function fetchAvatarMeta(kind: AvatarKind, id: number): Promise<AvatarMetaInfo | null> {
  const resp = await getAxiosInstance().get<ApiEnvelope<AvatarMetaInfo | null>>(AVATAR_ENDPOINTS[kind].meta(id));
  return unwrap(resp);
}

export async function fetchAvatarOriginal(kind: AvatarKind, id: number): Promise<Blob> {
  const resp = await fetch(AVATAR_ENDPOINTS[kind].original(id), { headers: buildAuthHeaders() });
  if (!resp.ok) {
    if (resp.status === 401) {
      signOut();
    }
    const { domain, severity } = httpErrorMeta(resp.status);
    const detail = await resp.text().catch(() => "");
    const base = i18n.global.t("error.DOWNLOAD_FAILED");
    const message = detail.trim() ? `${base}: ${detail.trim().slice(0, 200)}` : base;
    throw toAppError(
      "DOWNLOAD_FAILED",
      message,
      domain,
      severity,
      resp.status,
      false,
      resp.headers.get("x-request-id") ?? undefined,
    );
  }
  return resp.blob();
}

export function uploadAvatar(kind: AvatarKind, id: number, file: File): Promise<AvatarUploadResult> {
  const form = new FormData();
  form.append("file", file);
  return getAxiosInstance()
    .post<ApiEnvelope<AvatarUploadResult>>(AVATAR_ENDPOINTS[kind].upload(id), form, {
      headers: { "Content-Type": "multipart/form-data" },
    })
    .then(unwrap);
}
