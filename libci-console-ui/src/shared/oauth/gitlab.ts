/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { DelegateToken, DelegateTokenDropReason, DelegateTokenResponse, PendingLink } from "./common";
import {
  appendQueryParam,
  broadcastHandoff,
  claimHandoffMail,
  clearHandoffMail,
  clearSessionStateByPrefix,
  generatePkce,
  hasDelegateScope,
  isDelegateTokenExpired,
  isDelegateTokenUsable,
  isOwnHandoff,
  postHandoffMail,
  ssDel,
  ssGet,
  ssSet,
} from "./common";

const OAUTH_STATE_PREFIX = "libci.gitlab.oauth.";
const DELEGATE_TOKEN_PREFIX = "libci.gitlab.token.";
const PENDING_LINK_KEY = "libci.gitlab.pendingLink";

export interface GitLabOAuthState {
  gitInstanceId: string;
  projectId: number | null;
  codeVerifier: string;
  returnPath: string;
}

export type GitLabDelegateToken = DelegateToken;
export type GitLabPendingLink = PendingLink;
export type GitLabDelegateTokenResponse = DelegateTokenResponse;
export type GitLabDelegateTokenDropReason = DelegateTokenDropReason;

export { generatePkce, hasDelegateScope, isDelegateTokenExpired, isDelegateTokenUsable };

/** GitLab's authorize endpoint appends the challenge itself; the frontend only supplies state. */
export function appendStateParam(authorizeUrl: string, state: string): string {
  return appendQueryParam(authorizeUrl, "state", state);
}

export function saveOAuthState(state: string, data: GitLabOAuthState): void {
  ssSet(OAUTH_STATE_PREFIX + state, data);
}

export function loadOAuthState(state: string): GitLabOAuthState | null {
  return ssGet<GitLabOAuthState>(OAUTH_STATE_PREFIX + state);
}

export function clearOAuthState(state: string): void {
  ssDel(OAUTH_STATE_PREFIX + state);
}

export const REQUIRED_DELEGATE_SCOPE = "api";

export function saveDelegateToken(gitInstanceId: string, token: GitLabDelegateToken): void {
  ssSet(DELEGATE_TOKEN_PREFIX + gitInstanceId, token);
}

/** Must not store a token missing the required scope or already expired: it is guaranteed to 403. Returns the drop reason. */
export function saveDelegateTokenFromOAuth(
  gitInstanceId: string,
  token: GitLabDelegateTokenResponse,
): GitLabDelegateTokenDropReason | null {
  const stored: GitLabDelegateToken = {
    accessToken: token.accessToken,
    expiresIn: token.expiresIn ?? null,
    scope: token.scope ?? null,
    obtainedAt: Date.now(),
  };
  if (!isDelegateTokenUsable(stored, REQUIRED_DELEGATE_SCOPE)) {
    return hasDelegateScope(stored, REQUIRED_DELEGATE_SCOPE) ? "expired" : "scope-missing";
  }
  saveDelegateToken(gitInstanceId, stored);
  return null;
}

export function loadDelegateToken(gitInstanceId: string): GitLabDelegateToken | null {
  return ssGet<GitLabDelegateToken>(DELEGATE_TOKEN_PREFIX + gitInstanceId);
}

export function clearDelegateToken(gitInstanceId: string): void {
  ssDel(DELEGATE_TOKEN_PREFIX + gitInstanceId);
}

export function clearGitLabSessionState(): void {
  clearSessionStateByPrefix([OAUTH_STATE_PREFIX, DELEGATE_TOKEN_PREFIX], [PENDING_LINK_KEY]);
}

export function setPendingQuickLink(gitInstanceId: string, projectId: number | null): void {
  ssSet(PENDING_LINK_KEY, { gitInstanceId, projectId } satisfies GitLabPendingLink);
}

export function consumePendingQuickLink(): GitLabPendingLink | null {
  const v = ssGet<GitLabPendingLink>(PENDING_LINK_KEY);
  if (v) {
    ssDel(PENDING_LINK_KEY);
  }
  return v;
}

// Security: only a one-time code crosses tabs; verifier and token never do.
export const GITLAB_OAUTH_CHANNEL = "libci:gitlab-oauth";

export interface GitLabOAuthHandoff {
  type: "gitlab-oauth-code";
  state: string;
  code: string;
}

export function isGitLabOAuthHandoff(value: unknown): value is GitLabOAuthHandoff {
  if (value == null || typeof value !== "object") {
    return false;
  }
  const v = value as Partial<GitLabOAuthHandoff>;
  return v.type === "gitlab-oauth-code" && typeof v.state === "string" && typeof v.code === "string";
}

/** Guards cross-tab replay / forgery: any state not in flight in this tab is discarded. */
export function isOwnGitLabHandoff(data: unknown, pendingState: string | null): boolean {
  return isGitLabOAuthHandoff(data) && isOwnHandoff(data, "gitlab-oauth-code", pendingState);
}

export function broadcastGitLabHandoff(state: string, code: string): boolean {
  const supported = broadcastHandoff(GITLAB_OAUTH_CHANNEL, "gitlab-oauth-code", state, code);
  if (supported) {
    postHandoffMail(GITLAB_OAUTH_CHANNEL, state, code);
  }
  return supported;
}

export function claimGitLabHandoffMail(state: string): string | null {
  return claimHandoffMail(GITLAB_OAUTH_CHANNEL, state);
}

export function clearGitLabHandoffMail(state: string): void {
  clearHandoffMail(GITLAB_OAUTH_CHANNEL, state);
}
