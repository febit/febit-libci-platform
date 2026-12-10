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
describe("shared/oauth/gitlab 跨标签回传归属判定", () => {
  const envelope = { type: "gitlab-oauth-code", state: "s-1", code: "c-1" };

  it("合法信封才算回传消息", () => {
    expect(isGitLabOAuthHandoff(envelope)).toBe(true);
    expect(isGitLabOAuthHandoff(null)).toBe(false);
    expect(isGitLabOAuthHandoff("x")).toBe(false);
    expect(isGitLabOAuthHandoff({ type: "other", state: "s", code: "c" })).toBe(false);
    expect(isGitLabOAuthHandoff({ type: "gitlab-oauth-code", state: "s" })).toBe(false);
  });

  it("state 与本页在飞流程一致 → 认领", () => {
    expect(isOwnGitLabHandoff(envelope, "s-1")).toBe(true);
  });

  it("别的标签页 / 别的流程的 state → 丢弃", () => {
    expect(isOwnGitLabHandoff(envelope, "s-2")).toBe(false);
  });

  it("本页无在飞流程 → 丢弃（避免陈旧/伪造消息完成置换）", () => {
    expect(isOwnGitLabHandoff(envelope, null)).toBe(false);
  });
});

// Without crypto.subtle (insecure context) it must throw a diagnosable error, not the generic copy.
describe("shared/oauth/gitlab generatePkce", () => {
  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it("无 crypto.subtle（非安全上下文）→ 抛 OAUTH_INSECURE_CONTEXT", async () => {
    vi.stubGlobal("crypto", { getRandomValues: (b: Uint8Array) => b });
    await expect(generatePkce()).rejects.toMatchObject({ code: "OAUTH_INSECURE_CONTEXT" });
  });

  it("安全上下文可用 → 产出 state / code_verifier / code_challenge(S256)", async () => {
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
describe("shared/oauth/gitlab appendStateParam（只追加 state，不写 code_challenge）", () => {
  const base = "https://gitlab.test/oauth/authorize";

  it("有 query 时以 & 追加 state，且不写 code_challenge / code_challenge_method", () => {
    const url = appendStateParam(`${base}?response_type=code`, "st/1");
    expect(url).toBe(`${base}?response_type=code&state=st%2F1`);
    expect(url).not.toContain("code_challenge");
  });

  it("无 query 时以 ? 起始，仅带 state", () => {
    const url = appendStateParam(base, "s");
    expect(url).toBe(`${base}?state=s`);
    expect(url).not.toContain("code_challenge");
  });

  it("后端 authorizeUrl 已带 code_challenge → 原样保留，不重复追加", () => {
    const url = appendStateParam(`${base}?code_challenge=ch%2B2`, "s");
    expect(url).toBe(`${base}?code_challenge=ch%2B2&state=s`);
    expect(url.match(/code_challenge=/g)).toHaveLength(1);
  });
});

describe("shared/oauth/gitlab 委托令牌落库", () => {
  afterEach(() => {
    clearDelegateToken("inst-1");
  });

  it("必需作用域是 api（与 Gitea 的 write:repository 不同）", () => {
    expect(REQUIRED_DELEGATE_SCOPE).toBe("api");
  });

  it("由置换响应补 obtainedAt 后可按实例读回", () => {
    saveDelegateTokenFromOAuth("inst-1", { accessToken: "t-1", expiresIn: 3600, scope: "api" });
    const stored = loadDelegateToken("inst-1");
    expect(stored?.accessToken).toBe("t-1");
    expect(stored?.expiresIn).toBe(3600);
    expect(stored?.scope).toBe("api");
    expect(typeof stored?.obtainedAt).toBe("number");
  });

  it("响应缺 scope 时不落库并回报 scope-missing（与 restore() 同一判据）", () => {
    expect(saveDelegateTokenFromOAuth("inst-1", { accessToken: "t-2" })).toBe("scope-missing");
    expect(loadDelegateToken("inst-1")).toBeNull();
  });

  it("作用域在但已过期 → 不落库并回报 expired", () => {
    expect(saveDelegateTokenFromOAuth("inst-1", { accessToken: "t-x", expiresIn: 1, scope: "api" })).toBe("expired");
    expect(loadDelegateToken("inst-1")).toBeNull();
  });

  it("合格令牌落库并回报 null", () => {
    expect(saveDelegateTokenFromOAuth("inst-1", { accessToken: "t-3", scope: "api" })).toBeNull();
    expect(loadDelegateToken("inst-1")?.accessToken).toBe("t-3");
  });
});

describe("shared/oauth/gitlab 委托令牌可用性", () => {
  const now = 1_000_000_000_000;
  const base = { accessToken: "t", scope: "api", obtainedAt: now };

  it("scope 覆盖且未过期 → 可用", () => {
    const token = { ...base, expiresIn: 3600 };
    expect(isDelegateTokenExpired(token, now)).toBe(false);
    expect(isDelegateTokenUsable(token, REQUIRED_DELEGATE_SCOPE, now)).toBe(true);
  });

  it("已过期（含 60s 余量）→ 不可用", () => {
    const token = { ...base, expiresIn: 60 };
    expect(isDelegateTokenExpired(token, now)).toBe(true);
    expect(isDelegateTokenUsable(token, REQUIRED_DELEGATE_SCOPE, now)).toBe(false);
  });

  it("未声明有效期（GitLab 未配置过期时间）→ 视为长期有效", () => {
    expect(isDelegateTokenExpired(base, now)).toBe(false);
    expect(isDelegateTokenExpired({ ...base, expiresIn: 0 }, now)).toBe(false);
    expect(isDelegateTokenUsable(base, REQUIRED_DELEGATE_SCOPE, now)).toBe(true);
  });

  it("scope 不足 → 不可用", () => {
    const token = { ...base, expiresIn: 3600, scope: "read_api" };
    expect(isDelegateTokenUsable(token, REQUIRED_DELEGATE_SCOPE, now)).toBe(false);
  });
});

describe("shared/oauth/gitlab pending link 与 session 清理", () => {
  afterEach(() => {
    sessionStorage.clear();
  });

  it("setPendingQuickLink → consumePendingQuickLink 读出并清空（一次性）", () => {
    setPendingQuickLink("g1", 42);
    expect(consumePendingQuickLink()).toEqual({ gitInstanceId: "g1", projectId: 42 });
    expect(consumePendingQuickLink()).toBeNull();
  });

  it("projectId 可为 null", () => {
    setPendingQuickLink("g1", null);
    expect(consumePendingQuickLink()).toEqual({ gitInstanceId: "g1", projectId: null });
  });

  it("clearGitLabSessionState 清掉 oauth state / token / pendingLink，保留无关 key", () => {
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

  it("无 BroadcastChannel → 返回 false（不抛错）", () => {
    vi.stubGlobal("BroadcastChannel", undefined);
    expect(broadcastGitLabHandoff("s", "c")).toBe(false);
  });

  it("有 BroadcastChannel → 用专属频道广播 code 信封并定时关闭", () => {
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
