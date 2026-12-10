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

const OAUTH_STATE_PREFIX = "libci.gitea.oauth.";
const DELEGATE_TOKEN_PREFIX = "libci.gitea.token.";
const PENDING_LINK_KEY = "libci.gitea.pendingLink";

export interface GiteaOAuthState {
  gitInstanceId: string;
  projectId: number | null;
  codeVerifier: string;
  returnPath: string;
}

export type GiteaDelegateToken = DelegateToken;
export type GiteaPendingLink = PendingLink;
export type GiteaDelegateTokenResponse = DelegateTokenResponse;
export type GiteaDelegateTokenDropReason = DelegateTokenDropReason;

export { generatePkce, hasDelegateScope, isDelegateTokenExpired, isDelegateTokenUsable };

export function appendPkceParams(authorizeUrl: string, state: string, codeChallenge: string): string {
  const withState = appendQueryParam(authorizeUrl, "state", state);
  const withChallenge = appendQueryParam(withState, "code_challenge", codeChallenge);
  return /code_challenge_method=/.test(withChallenge)
    ? withChallenge
    : appendQueryParam(withChallenge, "code_challenge_method", "S256");
}

export function saveOAuthState(state: string, data: GiteaOAuthState): void {
  ssSet(OAUTH_STATE_PREFIX + state, data);
}

export function loadOAuthState(state: string): GiteaOAuthState | null {
  return ssGet<GiteaOAuthState>(OAUTH_STATE_PREFIX + state);
}

export function clearOAuthState(state: string): void {
  ssDel(OAUTH_STATE_PREFIX + state);
}

export const REQUIRED_DELEGATE_SCOPE = "write:repository";

export function saveDelegateToken(gitInstanceId: string, token: GiteaDelegateToken): void {
  ssSet(DELEGATE_TOKEN_PREFIX + gitInstanceId, token);
}

/** Must not store a token missing the required scope or already expired: it is guaranteed to 403. Returns the drop reason. */
export function saveDelegateTokenFromOAuth(
  gitInstanceId: string,
  token: GiteaDelegateTokenResponse,
): GiteaDelegateTokenDropReason | null {
  const stored: GiteaDelegateToken = {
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

export function loadDelegateToken(gitInstanceId: string): GiteaDelegateToken | null {
  return ssGet<GiteaDelegateToken>(DELEGATE_TOKEN_PREFIX + gitInstanceId);
}

export function clearDelegateToken(gitInstanceId: string): void {
  ssDel(DELEGATE_TOKEN_PREFIX + gitInstanceId);
}

export function clearGiteaSessionState(): void {
  clearSessionStateByPrefix([OAUTH_STATE_PREFIX, DELEGATE_TOKEN_PREFIX], [PENDING_LINK_KEY]);
}

export function setPendingQuickLink(gitInstanceId: string, projectId: number | null): void {
  ssSet(PENDING_LINK_KEY, { gitInstanceId, projectId } satisfies GiteaPendingLink);
}

export function consumePendingQuickLink(): GiteaPendingLink | null {
  const v = ssGet<GiteaPendingLink>(PENDING_LINK_KEY);
  if (v) {
    ssDel(PENDING_LINK_KEY);
  }
  return v;
}

// Security: only a one-time code crosses tabs; verifier and token never do.
export const GITEA_OAUTH_CHANNEL = "libci:gitea-oauth";

export interface GiteaOAuthHandoff {
  type: "gitea-oauth-code";
  state: string;
  code: string;
}

export function isGiteaOAuthHandoff(value: unknown): value is GiteaOAuthHandoff {
  if (value == null || typeof value !== "object") {
    return false;
  }
  const v = value as Partial<GiteaOAuthHandoff>;
  return v.type === "gitea-oauth-code" && typeof v.state === "string" && typeof v.code === "string";
}

/** Guards cross-tab replay / forgery: any state not in flight in this tab is discarded. */
export function isOwnGiteaHandoff(data: unknown, pendingState: string | null): boolean {
  return isGiteaOAuthHandoff(data) && isOwnHandoff(data, "gitea-oauth-code", pendingState);
}

export function broadcastGiteaHandoff(state: string, code: string): boolean {
  const supported = broadcastHandoff(GITEA_OAUTH_CHANNEL, "gitea-oauth-code", state, code);
  if (supported) {
    postHandoffMail(GITEA_OAUTH_CHANNEL, state, code);
  }
  return supported;
}

export function claimGiteaHandoffMail(state: string): string | null {
  return claimHandoffMail(GITEA_OAUTH_CHANNEL, state);
}

export function clearGiteaHandoffMail(state: string): void {
  clearHandoffMail(GITEA_OAUTH_CHANNEL, state);
}
