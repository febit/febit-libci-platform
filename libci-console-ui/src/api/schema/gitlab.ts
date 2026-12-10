/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
export type GitLabAccessLevel = 0 | 5 | 10 | 20 | 30 | 40 | 50;

export const GITLAB_ACCESS_LEVEL = {
  NO_ACCESS: 0,
  MINIMAL_ACCESS: 5,
  GUEST: 10,
  REPORTER: 20,
  DEVELOPER: 30,
  MAINTAINER: 40,
  OWNER: 50,
} as const satisfies Record<string, GitLabAccessLevel>;

export interface GitLabProjectAccess {
  accessLevel?: GitLabAccessLevel | null;
}

export interface GitLabProjectPermissions {
  projectAccess?: GitLabProjectAccess | null;
  groupAccess?: GitLabProjectAccess | null;
}

export interface GitLabProjectNamespace {
  id?: number | null;
  fullPath?: string | null;
  kind?: string | null;
}

export interface GitLabProject {
  id?: number | null;
  name?: string | null;
  path?: string | null;
  pathWithNamespace?: string | null;
  nameWithNamespace?: string | null;
  namespace?: GitLabProjectNamespace | null;
  description?: string | null;
  webUrl?: string | null;
  httpUrlToRepo?: string | null;
  sshUrlToRepo?: string | null;
  defaultBranch?: string | null;
  visibility?: string | null;
  archived?: boolean | null;
  permissions?: GitLabProjectPermissions | null;
}

export interface GitLabOAuthAuthorizeVO {
  authorizeUrl?: string | null;
}

export interface GitLabOAuthTokenExchangeForm {
  code: string;
  codeVerifier: string;
}

/** Contract: never carries refresh_token. */
export interface GitLabOAuthTokenVO {
  accessToken: string;
  expiresIn?: number | null;
  tokenType?: string | null;
  scope?: string | null;
}

export interface GitLabRepoSearchForm {
  q?: string | null;
}

export interface GitLabWebhook {
  id?: number | null;
  name?: string | null;
  url?: string | null;
  events?: string[] | null;
  active?: boolean | null;
}

export interface GitLabBotRepoForm {
  gitInstanceId: number;
  projectPath: string;
}

export interface GitLabWebhookTargetForm {
  gitInstanceId: number;
  project: string;
}

/** Contract: the project access token is returned only at issuance. */
export interface GitLabBotVO {
  username: string;
  token: string;
  issuedAt?: string | null;
  expiresAt?: string | null;
}
