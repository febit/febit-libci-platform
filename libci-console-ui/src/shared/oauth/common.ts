/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { toAppError } from "@/shared/http/error";
import { logger } from "@/shared/utils/logger";

export interface DelegateToken {
  accessToken: string;
  expiresIn?: number | null;
  scope?: string | null;
  obtainedAt: number;
}

export interface DelegateTokenResponse {
  accessToken: string;
  expiresIn?: number | null;
  scope?: string | null;
}

export type DelegateTokenDropReason = "expired" | "scope-missing";

export interface PendingLink {
  gitInstanceId: string;
  projectId: number | null;
}

const VERIFIER_ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-._~";
export const DELEGATE_TOKEN_SKEW_MS = 60_000;

function randomBytes(n: number): Uint8Array {
  const bytes = new Uint8Array(n);
  crypto.getRandomValues(bytes);
  return bytes;
}

function base64UrlEncode(bytes: Uint8Array): string {
  let bin = "";
  for (const b of bytes) {
    bin += String.fromCharCode(b);
  }
  return btoa(bin).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/, "");
}

function randomString(len: number, alphabet: string): string {
  const bytes = randomBytes(len);
  let out = "";
  for (const b of bytes) {
    out = out + alphabet[b % alphabet.length];
  }
  return out;
}

function requireWebCrypto(): void {
  if (!globalThis.crypto?.subtle || typeof globalThis.crypto.getRandomValues !== "function") {
    throw toAppError(
      "OAUTH_INSECURE_CONTEXT",
      "Web Crypto API unavailable; a secure context (HTTPS or localhost) is required for PKCE",
      "business",
      "warn",
    );
  }
}

async function sha256Base64Url(input: string): Promise<string> {
  const data = new TextEncoder().encode(input);
  const digest = await crypto.subtle.digest("SHA-256", data);
  return base64UrlEncode(new Uint8Array(digest));
}

export async function generatePkce(): Promise<{ state: string; codeVerifier: string; codeChallenge: string }> {
  requireWebCrypto();
  const state = base64UrlEncode(randomBytes(32));
  const codeVerifier = randomString(64, VERIFIER_ALPHABET);
  const codeChallenge = await sha256Base64Url(codeVerifier);
  return { state, codeVerifier, codeChallenge };
}

export function appendQueryParam(authorizeUrl: string, name: string, value: string): string {
  const separator = authorizeUrl.includes("?") ? "&" : "?";
  return `${authorizeUrl}${separator}${name}=${encodeURIComponent(value)}`;
}

export function ssGet<T>(key: string): T | null {
  try {
    const raw = sessionStorage.getItem(key);
    return raw ? (JSON.parse(raw) as T) : null;
  } catch (e) {
    logger.warn("oauth", "Read failed", { key }, e);
    return null;
  }
}

export function ssSet(key: string, value: unknown): void {
  try {
    sessionStorage.setItem(key, JSON.stringify(value));
  } catch (e) {
    logger.warn("oauth", "Write failed", { key }, e);
  }
}

export function ssDel(key: string): void {
  try {
    sessionStorage.removeItem(key);
  } catch (e) {
    logger.warn("oauth", "Delete failed", { key }, e);
  }
}

export function hasDelegateScope(token: DelegateToken | null, required: string): boolean {
  if (!token?.scope) {
    return false;
  }
  return token.scope.split(/[\s,]+/).includes(required);
}

export function isDelegateTokenExpired(token: DelegateToken | null, now: number = Date.now()): boolean {
  if (!token || token.expiresIn == null || token.expiresIn <= 0) {
    return false;
  }
  return token.obtainedAt + token.expiresIn * 1000 - DELEGATE_TOKEN_SKEW_MS <= now;
}

export function isDelegateTokenUsable(
  token: DelegateToken | null,
  required: string,
  now: number = Date.now(),
): boolean {
  return hasDelegateScope(token, required) && !isDelegateTokenExpired(token, now);
}

export function clearSessionStateByPrefix(prefixes: readonly string[], exactKeys: readonly string[] = []): void {
  if (typeof sessionStorage === "undefined") {
    return;
  }
  const keys: string[] = [];
  for (let i = 0; i < sessionStorage.length; i++) {
    const key = sessionStorage.key(i);
    if (key && (prefixes.some(prefix => key.startsWith(prefix)) || exactKeys.includes(key))) {
      keys.push(key);
    }
  }
  for (const key of keys) {
    ssDel(key);
  }
}

export function isOwnHandoff(data: unknown, expectedType: string, pendingState: string | null): boolean {
  if (data == null || typeof data !== "object") {
    return false;
  }
  const v = data as { type?: unknown; state?: unknown; code?: unknown };
  return (
    v.type === expectedType
    && typeof v.state === "string"
    && typeof v.code === "string"
    && pendingState != null
    && v.state === pendingState
  );
}

export function broadcastHandoff(channelName: string, type: string, state: string, code: string): boolean {
  if (typeof BroadcastChannel === "undefined") {
    return false;
  }
  const channel = new BroadcastChannel(channelName);
  channel.postMessage({ type, state, code });
  window.setTimeout(() => channel.close(), 1000);
  return true;
}

const HANDOFF_MAIL_TTL_MS = 60_000;

interface HandoffMail {
  code: string;
  at: number;
}

/**
 * Cross-tab mail: postMessage is async and can be lost when the sender closes immediately.
 * localStorage is synchronous and survives the tab, so the opener can claim the code on timeout.
 */
export function postHandoffMail(channelName: string, state: string, code: string): void {
  try {
    localStorage.setItem(
      `${channelName}:mail:${state}`,
      JSON.stringify({ code, at: Date.now() } satisfies HandoffMail),
    );
  } catch (e) {
    logger.warn("oauth", "Handoff mail write failed", { channelName }, e);
  }
}

/** Reads and removes the mail atomically enough for a single opener: the first claim wins. */
export function claimHandoffMail(channelName: string, state: string): string | null {
  const key = `${channelName}:mail:${state}`;
  try {
    const raw = localStorage.getItem(key);
    localStorage.removeItem(key);
    if (!raw) {
      return null;
    }
    const mail = JSON.parse(raw) as HandoffMail;
    if (typeof mail.code !== "string" || typeof mail.at !== "number" || Date.now() - mail.at > HANDOFF_MAIL_TTL_MS) {
      return null;
    }
    return mail.code;
  } catch (e) {
    logger.warn("oauth", "Handoff mail read failed", { channelName }, e);
    return null;
  }
}

export function clearHandoffMail(channelName: string, state: string): void {
  try {
    localStorage.removeItem(`${channelName}:mail:${state}`);
  } catch (e) {
    logger.warn("oauth", "Handoff mail clear failed", { channelName }, e);
  }
}
