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
vi.mock("@/shared/composables/useFeedback", async importOriginal => ({
  ...(await importOriginal<typeof import("@/shared/composables/useFeedback")>()),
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

  it("login stores session, loads context and connects realtime", async () => {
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

  it("quickLogin(true) writes admin code and uses fake username as token", async () => {
    const { quickLogin } = scope.run(() => useLogin())!;
    await quickLogin("dev", true);

    expect(useAuthStore().token).toBe("Fake dev");
    expect(useAuthStore().isAdmin).toBe(true);
    expect(loadSessionContext).toHaveBeenCalledOnce();
    expect(connectRealtime).toHaveBeenCalledOnce();
  });

  it("quickLogin(false) skips admin code", async () => {
    const { quickLogin } = scope.run(() => useLogin())!;
    await quickLogin("dev", false);

    expect(useAuthStore().isAdmin).toBe(false);
    expect(loadSessionContext).toHaveBeenCalledOnce();
  });

  it("logout clears local session after AuthApi.logout", async () => {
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

  it("login with MFA required: no session, exposes challenge token and account, returns to idle", async () => {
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

  it("loginMfa clears challenge after exchanging token and code for session", async () => {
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

  it("loginMfa keeps challenge on bad code for retry", async () => {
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

  it("cancelMfa returns to password step", async () => {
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

  it("login failure sets error, stores nothing and skips context load", async () => {
    vi.mocked(AuthApi.login).mockRejectedValue(new Error("401"));

    const { login, state } = scope.run(() => useLogin())!;
    await login("alice", "x");

    expect(AuthApi.login).toHaveBeenCalledOnce();
    expect(state.value.kind).toBe("error");
    expect(useAuthStore().token).toBeNull();
    expect(loadSessionContext).not.toHaveBeenCalled();
  });

  it("login strict mode rolls back session and sets error on context failure", async () => {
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

  it("quickLogin lenient mode keeps session on context failure", async () => {
    vi.mocked(loadSessionContext).mockRejectedValue(new Error("404"));

    const { quickLogin, state } = scope.run(() => useLogin())!;
    await quickLogin("dev", true);

    expect(state.value.kind).toBe("success");
    expect(useAuthStore().token).toBe("Fake dev");
    expect(connectRealtime).toHaveBeenCalledOnce();
  });

  it("session cleared by transport (401) during context load: both entries report no success", async () => {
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

  it("quickLogin defaults asAdmin=true and writes admin code", async () => {
    const { quickLogin } = scope.run(() => useLogin())!;
    await quickLogin("dev");

    expect(useAuthStore().isAdmin).toBe(true);
    expect(loadSessionContext).toHaveBeenCalledOnce();
  });

  it("logout clears local session even when AuthApi.logout throws", async () => {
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
