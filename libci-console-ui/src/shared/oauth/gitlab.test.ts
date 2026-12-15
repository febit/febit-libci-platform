/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { afterEach, describe, expect, it, vi } from "vitest";

import {
  appendStateParam,
  broadcastGitLabHandoff,
  clearDelegateToken,
  clearGitLabSessionState,
  consumePendingQuickLink,
  generatePkce,
  GITLAB_OAUTH_CHANNEL,
  isDelegateTokenExpired,
  isDelegateTokenUsable,
  isGitLabOAuthHandoff,
  isOwnGitLabHandoff,
  loadDelegateToken,
  loadOAuthState,
  REQUIRED_DELEGATE_SCOPE,
  saveDelegateToken,
  saveDelegateTokenFromOAuth,
  saveOAuthState,
  setPendingQuickLink,
} from "@/shared/oauth/gitlab";

// BroadcastChannel reaches every same-origin tab: only this tab's in-flight state is accepted.
describe("shared/oauth/gitlab cross-tab callback ownership", () => {
  const envelope = { type: "gitlab-oauth-code", state: "s-1", code: "c-1" };

  it("only valid envelope counts as callback", () => {
    expect(isGitLabOAuthHandoff(envelope)).toBe(true);
    expect(isGitLabOAuthHandoff(null)).toBe(false);
    expect(isGitLabOAuthHandoff("x")).toBe(false);
    expect(isGitLabOAuthHandoff({ type: "other", state: "s", code: "c" })).toBe(false);
    expect(isGitLabOAuthHandoff({ type: "gitlab-oauth-code", state: "s" })).toBe(false);
  });

  it("state matching this page's pending flow -> claimed", () => {
    expect(isOwnGitLabHandoff(envelope, "s-1")).toBe(true);
  });

  it("state from another tab / flow -> discarded", () => {
    expect(isOwnGitLabHandoff(envelope, "s-2")).toBe(false);
  });

  it("no pending flow -> discarded (avoids stale/forged message completing exchange)", () => {
    expect(isOwnGitLabHandoff(envelope, null)).toBe(false);
  });
});

// Without crypto.subtle (insecure context) it must throw a diagnosable error, not the generic copy.
describe("shared/oauth/gitlab generatePkce", () => {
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

// GitLab's authorize URL already carries the challenge (sent to backend as a query param); only state is appended.
describe("shared/oauth/gitlab appendStateParam (appends state only, no code_challenge)", () => {
  const base = "https://gitlab.test/oauth/authorize";

  it("with query, appends state with & and no code_challenge / code_challenge_method", () => {
    const url = appendStateParam(`${base}?response_type=code`, "st/1");
    expect(url).toBe(`${base}?response_type=code&state=st%2F1`);
    expect(url).not.toContain("code_challenge");
  });

  it("no query -> starts with ?, state only", () => {
    const url = appendStateParam(base, "s");
    expect(url).toBe(`${base}?state=s`);
    expect(url).not.toContain("code_challenge");
  });

  it("backend authorizeUrl with code_challenge -> kept as-is, not duplicated", () => {
    const url = appendStateParam(`${base}?code_challenge=ch%2B2`, "s");
    expect(url).toBe(`${base}?code_challenge=ch%2B2&state=s`);
    expect(url.match(/code_challenge=/g)).toHaveLength(1);
  });
});

describe("shared/oauth/gitlab token persistence", () => {
  afterEach(() => {
    clearDelegateToken("inst-1");
  });

  it("required scope is api (unlike Gitea's write:repository)", () => {
    expect(REQUIRED_DELEGATE_SCOPE).toBe("api");
  });

  it("adds obtainedAt from exchange response, readable per instance", () => {
    saveDelegateTokenFromOAuth("inst-1", { accessToken: "t-1", expiresIn: 3600, scope: "api" });
    const stored = loadDelegateToken("inst-1");
    expect(stored?.accessToken).toBe("t-1");
    expect(stored?.expiresIn).toBe(3600);
    expect(stored?.scope).toBe("api");
    expect(typeof stored?.obtainedAt).toBe("number");
  });

  it("missing scope -> not persisted, reports scope-missing (same check as restore())", () => {
    expect(saveDelegateTokenFromOAuth("inst-1", { accessToken: "t-2" })).toBe("scope-missing");
    expect(loadDelegateToken("inst-1")).toBeNull();
  });

  it("scope present but expired -> not persisted, reports expired", () => {
    expect(saveDelegateTokenFromOAuth("inst-1", { accessToken: "t-x", expiresIn: 1, scope: "api" })).toBe("expired");
    expect(loadDelegateToken("inst-1")).toBeNull();
  });

  it("valid token persisted, returns null", () => {
    expect(saveDelegateTokenFromOAuth("inst-1", { accessToken: "t-3", scope: "api" })).toBeNull();
    expect(loadDelegateToken("inst-1")?.accessToken).toBe("t-3");
  });
});

describe("shared/oauth/gitlab token usability", () => {
  const now = 1_000_000_000_000;
  const base = { accessToken: "t", scope: "api", obtainedAt: now };

  it("scope covered and not expired -> usable", () => {
    const token = { ...base, expiresIn: 3600 };
    expect(isDelegateTokenExpired(token, now)).toBe(false);
    expect(isDelegateTokenUsable(token, REQUIRED_DELEGATE_SCOPE, now)).toBe(true);
  });

  it("expired (incl. 60s margin) -> not usable", () => {
    const token = { ...base, expiresIn: 60 };
    expect(isDelegateTokenExpired(token, now)).toBe(true);
    expect(isDelegateTokenUsable(token, REQUIRED_DELEGATE_SCOPE, now)).toBe(false);
  });

  it("no expiry declared (GitLab not configured) -> treated as long-lived", () => {
    expect(isDelegateTokenExpired(base, now)).toBe(false);
    expect(isDelegateTokenExpired({ ...base, expiresIn: 0 }, now)).toBe(false);
    expect(isDelegateTokenUsable(base, REQUIRED_DELEGATE_SCOPE, now)).toBe(true);
  });

  it("insufficient scope -> not usable", () => {
    const token = { ...base, expiresIn: 3600, scope: "read_api" };
    expect(isDelegateTokenUsable(token, REQUIRED_DELEGATE_SCOPE, now)).toBe(false);
  });
});

describe("shared/oauth/gitlab pending link and session cleanup", () => {
  afterEach(() => {
    sessionStorage.clear();
  });

  it("setPendingQuickLink -> consumePendingQuickLink reads and clears (one-time)", () => {
    setPendingQuickLink("g1", 42);
    expect(consumePendingQuickLink()).toEqual({ gitInstanceId: "g1", projectId: 42 });
    expect(consumePendingQuickLink()).toBeNull();
  });

  it("projectId can be null", () => {
    setPendingQuickLink("g1", null);
    expect(consumePendingQuickLink()).toEqual({ gitInstanceId: "g1", projectId: null });
  });

  it("clearGitLabSessionState clears oauth state / token / pendingLink, keeps unrelated keys", () => {
    saveOAuthState("s1", { gitInstanceId: "g1", projectId: null, codeVerifier: "v", returnPath: "/" });
    saveDelegateToken("g1", { accessToken: "t", obtainedAt: Date.now() });
    setPendingQuickLink("g1", null);
    sessionStorage.setItem("unrelated", "keep");

    clearGitLabSessionState();

    expect(loadOAuthState("s1")).toBeNull();
    expect(loadDelegateToken("g1")).toBeNull();
    expect(consumePendingQuickLink()).toBeNull();
    expect(sessionStorage.getItem("unrelated")).toBe("keep");
  });
});

describe("shared/oauth/gitlab broadcastGitLabHandoff", () => {
  class BroadcastChannelMock {
    static instances: BroadcastChannelMock[] = [];
    postMessage = vi.fn();
    close = vi.fn();

    constructor(public name: string) {
      BroadcastChannelMock.instances.push(this);
    }
  }

  afterEach(() => {
    vi.unstubAllGlobals();
    vi.useRealTimers();
    BroadcastChannelMock.instances.length = 0;
  });

  it("no BroadcastChannel -> returns false (no throw)", () => {
    vi.stubGlobal("BroadcastChannel", undefined);
    expect(broadcastGitLabHandoff("s", "c")).toBe(false);
  });

  it("with BroadcastChannel -> broadcasts code envelope on dedicated channel and closes on timer", () => {
    vi.useFakeTimers();
    vi.stubGlobal("BroadcastChannel", BroadcastChannelMock);

    expect(broadcastGitLabHandoff("s1", "c1")).toBe(true);
    const channel = BroadcastChannelMock.instances[0]!;
    expect(channel.name).toBe(GITLAB_OAUTH_CHANNEL);
    expect(channel.postMessage).toHaveBeenCalledWith({ type: "gitlab-oauth-code", state: "s1", code: "c1" });
    expect(channel.close).not.toHaveBeenCalled();

    vi.advanceTimersByTime(1000);
    expect(channel.close).toHaveBeenCalledOnce();
  });
});
