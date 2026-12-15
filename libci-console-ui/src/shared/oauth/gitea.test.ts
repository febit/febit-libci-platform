/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { afterEach, describe, expect, it, vi } from "vitest";

import {
  appendPkceParams,
  clearDelegateToken,
  generatePkce,
  isDelegateTokenExpired,
  isDelegateTokenUsable,
  isGiteaOAuthHandoff,
  isOwnGiteaHandoff,
  loadDelegateToken,
  saveDelegateTokenFromOAuth,
} from "@/shared/oauth/gitea";

// BroadcastChannel reaches every same-origin tab: only this tab's in-flight state is accepted.
describe("shared/oauth/gitea cross-tab callback ownership", () => {
  const envelope = { type: "gitea-oauth-code", state: "s-1", code: "c-1" };

  it("only valid envelope counts as callback", () => {
    expect(isGiteaOAuthHandoff(envelope)).toBe(true);
    expect(isGiteaOAuthHandoff(null)).toBe(false);
    expect(isGiteaOAuthHandoff("x")).toBe(false);
    expect(isGiteaOAuthHandoff({ type: "other", state: "s", code: "c" })).toBe(false);
    expect(isGiteaOAuthHandoff({ type: "gitea-oauth-code", state: "s" })).toBe(false);
  });

  it("state matching this page's pending flow -> claimed", () => {
    expect(isOwnGiteaHandoff(envelope, "s-1")).toBe(true);
  });

  it("state from another tab / flow -> discarded", () => {
    expect(isOwnGiteaHandoff(envelope, "s-2")).toBe(false);
  });

  it("no pending flow -> discarded (avoids stale/forged message completing exchange)", () => {
    expect(isOwnGiteaHandoff(envelope, null)).toBe(false);
  });
});

// Without crypto.subtle (insecure context) it must throw a diagnosable error, not the generic copy.
describe("shared/oauth/gitea generatePkce", () => {
  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it("no crypto.subtle (insecure context) -> throws OAUTH_INSECURE_CONTEXT", async () => {
    vi.stubGlobal("crypto", { getRandomValues: (b: Uint8Array) => b });
    await expect(generatePkce()).rejects.toMatchObject({ code: "OAUTH_INSECURE_CONTEXT" });
  });

  it("secure context -> produces state / code_verifier / code_challenge(S256)", async () => {
    vi.stubGlobal("crypto", {
      getRandomValues: (b: Uint8Array) => b,
      subtle: { digest: async () => new Uint8Array(32).buffer },
    });
    const { state, codeVerifier, codeChallenge } = await generatePkce();
    expect(state).toMatch(/^[\w.~-]+$/);
    expect(codeVerifier).toHaveLength(64);
    expect(codeVerifier).toMatch(/^[\w.~-]+$/);
    expect(codeChallenge).toMatch(/^[\w-]+$/);
    expect(codeChallenge).not.toContain("=");
  });
});

describe("shared/oauth/gitea appendPkceParams", () => {
  it("appends state and code_challenge, fills code_challenge_method if missing", () => {
    expect(appendPkceParams("https://gitea.test/login/oauth/authorize?response_type=code", "st/1", "ch+2")).toBe(
      "https://gitea.test/login/oauth/authorize?response_type=code&state=st%2F1&code_challenge=ch%2B2&code_challenge_method=S256",
    );
  });

  it("does not duplicate code_challenge_method when backend already set it", () => {
    const url = appendPkceParams(
      "https://gitea.test/login/oauth/authorize?response_type=code&code_challenge_method=S256",
      "s",
      "c",
    );
    expect(url).toBe(
      "https://gitea.test/login/oauth/authorize?response_type=code&code_challenge_method=S256&state=s&code_challenge=c",
    );
  });

  it("starts with ? when no query", () => {
    expect(appendPkceParams("https://gitea.test/login/oauth/authorize", "s", "c")).toBe(
      "https://gitea.test/login/oauth/authorize?state=s&code_challenge=c&code_challenge_method=S256",
    );
  });
});

describe("shared/oauth/gitea token persistence", () => {
  afterEach(() => {
    clearDelegateToken("inst-1");
  });

  it("adds obtainedAt from exchange response, readable per instance", () => {
    saveDelegateTokenFromOAuth("inst-1", { accessToken: "t-1", expiresIn: 3600, scope: "write:repository" });
    const stored = loadDelegateToken("inst-1");
    expect(stored?.accessToken).toBe("t-1");
    expect(stored?.expiresIn).toBe(3600);
    expect(stored?.scope).toBe("write:repository");
    expect(typeof stored?.obtainedAt).toBe("number");
  });

  it("missing scope -> not persisted, reports scope-missing (same check as restore())", () => {
    expect(saveDelegateTokenFromOAuth("inst-1", { accessToken: "t-2" })).toBe("scope-missing");
    expect(loadDelegateToken("inst-1")).toBeNull();
  });

  it("valid token persisted, returns null", () => {
    expect(saveDelegateTokenFromOAuth("inst-1", { accessToken: "t-3", scope: "write:repository" })).toBeNull();
    expect(loadDelegateToken("inst-1")?.accessToken).toBe("t-3");
  });
});

describe("shared/oauth/gitea token usability", () => {
  const now = 1_000_000_000_000;
  const base = { accessToken: "t", scope: "write:repository", obtainedAt: now };

  it("scope covered and not expired -> usable", () => {
    const token = { ...base, expiresIn: 3600 };
    expect(isDelegateTokenExpired(token, now)).toBe(false);
    expect(isDelegateTokenUsable(token, "write:repository", now)).toBe(true);
  });

  it("expired (incl. 60s margin) -> not usable", () => {
    const token = { ...base, expiresIn: 60 };
    expect(isDelegateTokenExpired(token, now)).toBe(true);
    expect(isDelegateTokenUsable(token, "write:repository", now)).toBe(false);
  });

  it("no expiry declared (Gitea not configured) -> treated as long-lived", () => {
    expect(isDelegateTokenExpired(base, now)).toBe(false);
    expect(isDelegateTokenExpired({ ...base, expiresIn: 0 }, now)).toBe(false);
    expect(isDelegateTokenUsable(base, "write:repository", now)).toBe(true);
  });

  it("insufficient scope -> not usable", () => {
    const token = { ...base, expiresIn: 3600, scope: "read:repository" };
    expect(isDelegateTokenUsable(token, "write:repository", now)).toBe(false);
  });
});
