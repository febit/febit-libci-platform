/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
export type AvatarKind = "account" | "project" | "project-space";

/** Contract: original pixels, always square (w === h). */
export interface AvatarCrop {
  x: number;
  y: number;
  w: number;
  h: number;
}

export interface AvatarForm {
  crop?: AvatarCrop;
}

export interface AvatarMetaInfo {
  crop?: AvatarCrop | null;
  master?: { fmt?: string; w?: number; h?: number } | null;
}

export interface AvatarUploadResult {
  width: number;
  height: number;
  crop: AvatarCrop;
  masterFormat: string;
  masterContentType: string;
  masterBase64: string;
}
