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
describe("shared/oauth/gitea 跨标签回传归属判定", () => {
  const envelope = { type: "gitea-oauth-code", state: "s-1", code: "c-1" };

  it("合法信封才算回传消息", () => {
    expect(isGiteaOAuthHandoff(envelope)).toBe(true);
    expect(isGiteaOAuthHandoff(null)).toBe(false);
    expect(isGiteaOAuthHandoff("x")).toBe(false);
    expect(isGiteaOAuthHandoff({ type: "other", state: "s", code: "c" })).toBe(false);
    expect(isGiteaOAuthHandoff({ type: "gitea-oauth-code", state: "s" })).toBe(false);
  });

  it("state 与本页在飞流程一致 → 认领", () => {
    expect(isOwnGiteaHandoff(envelope, "s-1")).toBe(true);
  });

  it("别的标签页 / 别的流程的 state → 丢弃", () => {
    expect(isOwnGiteaHandoff(envelope, "s-2")).toBe(false);
  });

  it("本页无在飞流程 → 丢弃（避免陈旧/伪造消息完成置换）", () => {
    expect(isOwnGiteaHandoff(envelope, null)).toBe(false);
  });
});

// Without crypto.subtle (insecure context) it must throw a diagnosable error, not the generic copy.
describe("shared/oauth/gitea generatePkce", () => {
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

describe("shared/oauth/gitea appendPkceParams", () => {
  it("追加 state 与 code_challenge，并兜底补 code_challenge_method", () => {
    expect(appendPkceParams("https://gitea.test/login/oauth/authorize?response_type=code", "st/1", "ch+2")).toBe(
      "https://gitea.test/login/oauth/authorize?response_type=code&state=st%2F1&code_challenge=ch%2B2&code_challenge_method=S256",
    );
  });

  it("后端已带 code_challenge_method 时不重复追加", () => {
    const url = appendPkceParams(
      "https://gitea.test/login/oauth/authorize?response_type=code&code_challenge_method=S256",
      "s",
      "c",
    );
    expect(url).toBe(
      "https://gitea.test/login/oauth/authorize?response_type=code&code_challenge_method=S256&state=s&code_challenge=c",
    );
  });

  it("无 query 时以 ? 起始", () => {
    expect(appendPkceParams("https://gitea.test/login/oauth/authorize", "s", "c")).toBe(
      "https://gitea.test/login/oauth/authorize?state=s&code_challenge=c&code_challenge_method=S256",
    );
  });
});

describe("shared/oauth/gitea 委托令牌落库", () => {
  afterEach(() => {
    clearDelegateToken("inst-1");
  });

  it("由置换响应补 obtainedAt 后可按实例读回", () => {
    saveDelegateTokenFromOAuth("inst-1", { accessToken: "t-1", expiresIn: 3600, scope: "write:repository" });
    const stored = loadDelegateToken("inst-1");
    expect(stored?.accessToken).toBe("t-1");
    expect(stored?.expiresIn).toBe(3600);
    expect(stored?.scope).toBe("write:repository");
    expect(typeof stored?.obtainedAt).toBe("number");
  });

  it("响应缺 scope 时不落库并回报 scope-missing（与 restore() 同一判据）", () => {
    expect(saveDelegateTokenFromOAuth("inst-1", { accessToken: "t-2" })).toBe("scope-missing");
    expect(loadDelegateToken("inst-1")).toBeNull();
  });

  it("合格令牌落库并回报 null", () => {
    expect(saveDelegateTokenFromOAuth("inst-1", { accessToken: "t-3", scope: "write:repository" })).toBeNull();
    expect(loadDelegateToken("inst-1")?.accessToken).toBe("t-3");
  });
});

describe("shared/oauth/gitea 委托令牌可用性", () => {
  const now = 1_000_000_000_000;
  const base = { accessToken: "t", scope: "write:repository", obtainedAt: now };

  it("scope 覆盖且未过期 → 可用", () => {
    const token = { ...base, expiresIn: 3600 };
    expect(isDelegateTokenExpired(token, now)).toBe(false);
    expect(isDelegateTokenUsable(token, "write:repository", now)).toBe(true);
  });

  it("已过期（含 60s 余量）→ 不可用", () => {
    const token = { ...base, expiresIn: 60 };
    expect(isDelegateTokenExpired(token, now)).toBe(true);
    expect(isDelegateTokenUsable(token, "write:repository", now)).toBe(false);
  });

  it("未声明有效期（Gitea 未配置过期时间）→ 视为长期有效", () => {
    expect(isDelegateTokenExpired(base, now)).toBe(false);
    expect(isDelegateTokenExpired({ ...base, expiresIn: 0 }, now)).toBe(false);
    expect(isDelegateTokenUsable(base, "write:repository", now)).toBe(true);
  });

  it("scope 不足 → 不可用", () => {
    const token = { ...base, expiresIn: 3600, scope: "read:repository" };
    expect(isDelegateTokenUsable(token, "write:repository", now)).toBe(false);
  });
});
