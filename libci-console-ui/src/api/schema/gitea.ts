/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
export interface GiteaPermission {
  admin?: boolean | null;
  pull?: boolean | null;
  push?: boolean | null;
}

export interface GiteaUser {
  id?: number | null;
  login?: string | null;
  fullName?: string | null;
  email?: string | null;
  avatarUrl?: string | null;
  htmlUrl?: string | null;
}

export interface GiteaRepository {
  id?: number | null;
  name?: string | null;
  fullName?: string | null;
  description?: string | null;
  owner?: GiteaUser | null;
  private?: boolean | null;
  fork?: boolean | null;
  mirror?: boolean | null;
  archived?: boolean | null;
  defaultBranch?: string | null;
  language?: string | null;
  htmlUrl?: string | null;
  cloneUrl?: string | null;
  sshUrl?: string | null;
  starsCount?: number | null;
  updatedAt?: string | null;
  permissions?: GiteaPermission | null;
}

export interface GiteaOAuthAuthorizeVO {
  authorizeUrl?: string | null;
}

export interface GiteaOAuthTokenExchangeForm {
  code: string;
  codeVerifier: string;
}

/** Contract: never carries refresh_token. */
export interface GiteaOAuthTokenVO {
  accessToken: string;
  expiresIn?: number | null;
  tokenType?: string | null;
  scope?: string | null;
}

export interface GiteaRepoSearchForm {
  q?: string | null;
}

export interface GiteaWebhook {
  id?: number | null;
  name?: string | null;
  url?: string | null;
  events?: string[] | null;
  active?: boolean | null;
}

export interface GiteaBotRepoForm {
  gitInstanceId: number;
  owner: string;
  repo: string;
}

export interface GiteaBotInstanceForm {
  gitInstanceId: number;
}

export interface GiteaWebhookTargetForm {
  gitInstanceId: number;
  owner: string;
  repo: string;
}

/** Contract: the PAT is returned only at provisioning. */
export interface GiteaBotVO {
  username: string;
  token: string;
  issuedAt?: string | null;
  expiresAt?: string | null;
}
