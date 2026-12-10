/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { EffectScope } from "vue";
import { effectScope } from "vue";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { AuthApi } from "@/api";

import { useLogin } from "@/composables";
import { useAuthStore } from "@/stores/auth";
import { connectRealtime, loadSessionContext } from "@/stores/bootstrapSession";
import { useUserStore } from "@/stores/user";
import { setupPinia } from "@/test-utils/pinia";

import { stubLocalStorage } from "@/test/localStorage";

vi.mock("@/api", () => ({
  AuthApi: {
    login: vi.fn(),
    loginMfa: vi.fn(),
    logout: vi.fn(),
  },
}));

vi.mock("@/stores/bootstrapSession", () => ({
  loadSessionContext: vi.fn().mockResolvedValue(undefined),
  connectRealtime: vi.fn(),
}));
vi.mock("@/shared/composables/useFeedback", () => ({
  useFeedback: () => ({ notify: vi.fn(), modal: vi.fn() }),
}));

type LoginResult = Awaited<ReturnType<typeof AuthApi.login>>;

describe("composables/useLogin", () => {
  let scope: EffectScope;

  beforeEach(() => {
    stubLocalStorage();
    setupPinia();
    vi.clearAllMocks();
    vi.mocked(loadSessionContext).mockResolvedValue(undefined);
    scope = effectScope();
  });

  afterEach(() => scope.stop());

  it("login：落库后加载会话上下文并连接 realtime", async () => {
    vi.mocked(AuthApi.login).mockResolvedValue({
      token: "t",
      account: { id: 1, username: "alice" },
      expireAt: "2099-01-01T00:00:00Z",
    } as unknown as LoginResult);

    const { login } = scope.run(() => useLogin())!;
    await login("alice", "x", false);

    const auth = useAuthStore();
    expect(auth.token).toBe("t");
    expect(auth.username).toBe("alice");
    expect(loadSessionContext).toHaveBeenCalledOnce();
    expect(connectRealtime).toHaveBeenCalledOnce();
  });

  it("quickLogin(true) 写入 admin code 且 token 为 Fake 用户名", async () => {
    const { quickLogin } = scope.run(() => useLogin())!;
    await quickLogin("dev", true);

    expect(useAuthStore().token).toBe("Fake dev");
    expect(useAuthStore().isAdmin).toBe(true);
    expect(loadSessionContext).toHaveBeenCalledOnce();
    expect(connectRealtime).toHaveBeenCalledOnce();
  });

  it("quickLogin(false) 不写入 admin code", async () => {
    const { quickLogin } = scope.run(() => useLogin())!;
    await quickLogin("dev", false);

    expect(useAuthStore().isAdmin).toBe(false);
    expect(loadSessionContext).toHaveBeenCalledOnce();
  });

  it("logout：AuthApi.logout 后清空本地会话", async () => {
    vi.mocked(AuthApi.login).mockResolvedValue({
      token: "t",
      account: { username: "a" },
      expireAt: undefined,
    } as unknown as LoginResult);
    const { login, logout } = scope.run(() => useLogin())!;
    await login("a", "x");

    await logout();

    expect(AuthApi.logout).toHaveBeenCalledOnce();
    expect(useAuthStore().token).toBeNull();
    expect(useUserStore().profile).toBeNull();
  });

  it("login 需二次认证：不落会话，暴露挑战令牌与账号名且状态回到 idle", async () => {
    vi.mocked(AuthApi.login).mockResolvedValue({
      mfaRequired: true,
      mfaToken: "challenge",
      account: { username: "alice", displayName: "Alice" },
    } as unknown as LoginResult);

    const { login, state, mfaChallenge } = scope.run(() => useLogin())!;
    await login("alice", "x", false);

    expect(state.value.kind).toBe("idle");
    expect(mfaChallenge.value).toEqual({
      token: "challenge",
      username: "alice",
      displayName: "Alice",
      remember: false,
    });
    expect(useAuthStore().token).toBeNull();
    expect(loadSessionContext).not.toHaveBeenCalled();
  });

  it("loginMfa：挑战令牌 + 验证码换到会话后清空挑战", async () => {
    vi.mocked(AuthApi.login).mockResolvedValue({
      mfaRequired: true,
      mfaToken: "challenge",
    } as unknown as LoginResult);
    vi.mocked(AuthApi.loginMfa).mockResolvedValue({
      token: "t",
      account: { username: "alice" },
      expireAt: "2099-01-01T00:00:00Z",
    } as unknown as LoginResult);

    const { login, loginMfa, mfaChallenge } = scope.run(() => useLogin())!;
    await login("alice", "x", false);
    await loginMfa("123456");

    expect(AuthApi.loginMfa).toHaveBeenCalledWith({ body: { mfaToken: "challenge", code: "123456" } });
    expect(useAuthStore().token).toBe("t");
    expect(mfaChallenge.value).toBeNull();
    expect(connectRealtime).toHaveBeenCalledOnce();
  });

  it("loginMfa 验证码错误：保留挑战，可继续重试", async () => {
    vi.mocked(AuthApi.login).mockResolvedValue({
      mfaRequired: true,
      mfaToken: "challenge",
    } as unknown as LoginResult);
    vi.mocked(AuthApi.loginMfa).mockRejectedValue(new Error("422"));

    const { login, loginMfa, mfaChallenge, state } = scope.run(() => useLogin())!;
    await login("alice", "x", false);
    await loginMfa("000000");

    expect(state.value.kind).toBe("error");
    expect(mfaChallenge.value).not.toBeNull();
    expect(useAuthStore().token).toBeNull();
  });

  it("cancelMfa：放弃二次认证，回到密码步骤", async () => {
    vi.mocked(AuthApi.login).mockResolvedValue({
      mfaRequired: true,
      mfaToken: "challenge",
    } as unknown as LoginResult);

    const { login, cancelMfa, mfaChallenge, state } = scope.run(() => useLogin())!;
    await login("alice", "x", false);
    cancelMfa();

    expect(mfaChallenge.value).toBeNull();
    expect(state.value.kind).toBe("idle");
  });

  it("login 失败：state 置 error，不落库且不加载会话上下文", async () => {
    vi.mocked(AuthApi.login).mockRejectedValue(new Error("401"));

    const { login, state } = scope.run(() => useLogin())!;
    await login("alice", "x");

    expect(AuthApi.login).toHaveBeenCalledOnce();
    expect(state.value.kind).toBe("error");
    expect(useAuthStore().token).toBeNull();
    expect(loadSessionContext).not.toHaveBeenCalled();
  });

  it("login 严格模式：上下文加载失败即回滚会话并置 error（不留半登录态）", async () => {
    vi.mocked(AuthApi.login).mockResolvedValue({
      token: "t",
      account: { username: "alice" },
      expireAt: "2099-01-01T00:00:00Z",
    } as unknown as LoginResult);
    const boom = new Error("401 on /user");
    vi.mocked(loadSessionContext).mockRejectedValue(boom);

    const { login, state } = scope.run(() => useLogin())!;
    await login("alice", "x");

    expect(state.value.kind).toBe("error");
    expect(useAuthStore().token).toBeNull();
    expect(connectRealtime).not.toHaveBeenCalled();
  });

  it("quickLogin 宽松模式：上下文加载失败仍保留本地会话（后端不可用不阻断）", async () => {
    vi.mocked(loadSessionContext).mockRejectedValue(new Error("404"));

    const { quickLogin, state } = scope.run(() => useLogin())!;
    await quickLogin("dev", true);

    expect(state.value.kind).toBe("success");
    expect(useAuthStore().token).toBe("Fake dev");
    expect(connectRealtime).toHaveBeenCalledOnce();
  });

  it("上下文加载期间被传输层清会话（401）：两种入口都不得报成功", async () => {
    vi.mocked(loadSessionContext).mockImplementation(async () => {
      // The api client signs out on 401 before the request rejects.
      useAuthStore().logout();
      throw new Error("401");
    });

    const { quickLogin, state } = scope.run(() => useLogin())!;
    await quickLogin("dev", true);

    expect(state.value.kind).toBe("error");
    if (state.value.kind === "error") {
      expect(state.value.error.code).toBe("SESSION_NOT_ESTABLISHED");
    }
    expect(useAuthStore().token).toBeNull();
  });

  it("quickLogin 默认 asAdmin=true 写入 admin code", async () => {
    const { quickLogin } = scope.run(() => useLogin())!;
    await quickLogin("dev");

    expect(useAuthStore().isAdmin).toBe(true);
    expect(loadSessionContext).toHaveBeenCalledOnce();
  });

  it("logout 即使 AuthApi.logout 抛错仍清空本地会话", async () => {
    vi.mocked(AuthApi.login).mockResolvedValue({
      token: "t",
      account: { username: "a" },
      expireAt: undefined,
    } as unknown as LoginResult);
    const { login, logout } = scope.run(() => useLogin())!;
    await login("a", "x");
    expect(useAuthStore().token).toBe("t");

    vi.mocked(AuthApi.logout).mockRejectedValue(new Error("network"));
    await expect(logout()).rejects.toThrow("network");
    expect(AuthApi.logout).toHaveBeenCalledOnce();
    expect(useAuthStore().token).toBeNull();
    expect(useUserStore().profile).toBeNull();
  });
});
