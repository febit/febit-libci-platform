/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
export interface GitInstanceLiteVO {
  id?: number;
  slug?: string;
  name?: string;
  enabled?: boolean;
  quickLinkEnabled?: boolean;
  kind?: GitInstanceKind;
}

export interface GitInstanceBaseUrls {
  web?: string | null;
  api?: string | null;
  repoHttp?: string | null;
  repoHttps?: string | null;
  repoSsh?: string | null;
}

export interface GitInstanceVO {
  id?: number;
  slug?: string;
  name?: string;
  enabled?: boolean;
  kind?: GitInstanceKind;
  baseUrls?: GitInstanceBaseUrls;
}

export interface GitInstanceAdminVO {
  id: number;
  slug: string;
  name: string;
  enabled: boolean;
  kind: GitInstanceKind;
  baseUrls: GitInstanceBaseUrls;
  cmdbUid?: string | null;
  quickLinkEnabled?: boolean | null;
  quickLinkReady: boolean;
  adminCredential?: GitInstanceAdminCredentialVO | null;
  oauthCredential?: GitInstanceOauthCredentialVO | null;
  quickLinkConfig?: GitInstanceQuickLinkConfigVO | null;
  description?: string | null;
  createdBy?: string | null;
  updatedBy?: string | null;
  deletedAt?: string | null;
  createdAt: string;
  updatedAt: string;
}

export interface GitInstanceUpdateForm {
  name: string;
  description?: string;
  baseUrls?: GitInstanceBaseUrls;
  cmdbUid?: string;
}

export interface GitInstanceFilter {
  q?: string;
  slug?: string;
  enabled?: boolean;
  kind?: GitInstanceKind;
  name?: string;
  cmdbUid?: string;
}

export interface GitInstanceAdminFilter extends GitInstanceFilter {
  isDeleted?: boolean;
}

export interface GitInstanceAdminCreateInput {
  username: string;
  /** Plaintext; stored encrypted. */
  accessToken?: string;
}

export interface GitInstanceCreateForm {
  slug: string;
  name: string;
  enabled: boolean;
  kind: GitInstanceKind;
  description?: string;
  baseUrls?: GitInstanceBaseUrls;
  cmdbUid?: string;
  quickLinkEnabled?: boolean;
  adminCredential?: GitInstanceAdminCreateInput;
  oauthCredential?: GitInstanceOauthInput;
  quickLinkConfig?: GitInstanceQuickLinkConfigInput;
}

export type GitInstanceKind =
  | "GITEA_CE"
  | "GITEA_CLOUD"
  | "GITEA_ENTERPRISE"
  | "GITHUB"
  | "GITLAB_CE"
  | "GITLAB_PREMIUM"
  | "GITLAB_ULTIMATE"
  | "OTHERS";

export interface GiteaBot {
  usernamePrefix?: string;
  emailSuffix?: string;
}

export interface GitInstanceAdminInput {
  /** Token owner; blank keeps the existing value. */
  username: string;
  /** Plaintext input; blank keeps the existing secret. */
  accessToken?: string;
}

export interface GitInstanceOauthInput {
  /** Blank or null keeps the existing value. */
  clientId?: string;
  /** Plaintext; blank or null keeps the existing secret. */
  clientSecret?: string;
}

export interface GitInstanceQuickLinkConfigInput {
  giteaBot?: GiteaBot;
}

export interface GitInstanceAdminCredentialVO {
  username?: string;
  /** Reads never return the plaintext. */
  accessTokenConfigured?: boolean;
}

export interface GitInstanceOauthCredentialVO {
  clientId?: string;
  /** System-derived callback URL to register in the Git service. */
  redirectUri?: string;
  /** Reads never return the plaintext. */
  clientSecretConfigured?: boolean;
}

export interface GitInstanceQuickLinkConfigVO {
  giteaBot?: GiteaBot;
}
