/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
export interface AccountIdListQuery {
  ids: number[];
}

export interface AccountBriefForm {
  ids?: number[];
}

export interface AccountUpdateForm {
  displayName: string;
}

export interface AccountVO {
  id: number;
  username: string;
  displayName: string;
  status: AccountStatus;
  kind: AccountKind;
  mfaEnabled?: boolean | null;
  mfaEnrolledAt?: string | null;
  avatarRevision: number;
  createdAt: string;
  updatedAt: string;
  lastActiveAt?: string | null;
  lastLoginAt?: string | null;
  lastLoginIp?: string | null;
  createdBy: string;
  updatedBy: string;
}

export interface AccountPublicVO {
  id: number;
  username: string;
  displayName: string;
  status: AccountStatus;
  kind: AccountKind;
  avatarRevision: number;
}

export interface AccountCreateForm {
  username: string;
  displayName: string;
  status?: AccountStatus;
  kind?: AccountKind;
  password?: string;
}

export interface PasswordResetForm {
  password?: string;
}

export interface AccountFilter {
  q?: string;
  kind?: AccountKind;
  username?: string;
  status?: AccountStatus;
}

export interface AccountAdminFilter extends AccountFilter {
  isDeleted?: boolean;
}

export interface BotTokenVO {
  id: number;
  token: string;
  tokenExpiresAt: string;
}

export type AccountKind = "USER" | "BOT";
export type AccountStatus = "ACTIVE" | "BLOCKED" | "DEACTIVATED";
