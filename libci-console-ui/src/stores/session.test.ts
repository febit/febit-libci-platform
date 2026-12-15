/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { AuthApi } from "@/api";
import { useAuthStore } from "@/stores/auth";
import { setSessionAdoptedHook, useSessionStore } from "@/stores/session";
import type { AuthTokenVO } from "@/api/schema";
import type { MemberCtx } from "@/domain/permission";
import { stubLocalStorage } from "@/test/localStorage";
import { setupPinia } from "@/test-utils/pinia";

vi.mock("@/api", async importOriginal => {
  const actual = await importOriginal<typeof import("@/api")>();
  return { ...actual, AuthApi: { ...actual.AuthApi, renewToken: vi.fn() } };
});

vi.mock("@/stores/realtime", () => ({
  useRealtimeStore: () => ({ connect: vi.fn(), disconnect: vi.fn(), reauthenticate: vi.fn() }),
}));

const renew = vi.mocked(AuthApi.renewToken);
const NOW = new Date("2026-01-01T00:00:00Z");

function login(expiresInMs: number): void {
  useAuthStore().setSession("t1", { projectId: "" } as unknown as MemberCtx, Date.now() + expiresInMs, true, "alice");
}

beforeEach(() => {
  vi.useFakeTimers();
  vi.setSystemTime(NOW);
  stubLocalStorage();
  setupPinia();
  renew.mockReset();
  useSessionStore();
});

afterEach(() => {
  useSessionStore().$dispose();
  vi.clearAllTimers();
  vi.useRealTimers();
});

function storageEvent(key: string | null, newValue: string | null): void {
  window.dispatchEvent(new StorageEvent("storage", { key, newValue }));
}

describe("stores/session", () => {
  it("renews after half the lifetime (60min -> renew at 30min)", async () => {
    login(3_600_000);
    await vi.advanceTimersByTimeAsync(0);

    await vi.advanceTimersByTimeAsync(1_799_000);
    expect(renew).not.toHaveBeenCalled();

    renew.mockResolvedValue({ token: "t2", expireAt: new Date(Date.now() + 3_600_000).toISOString() });
    await vi.advanceTimersByTimeAsync(1_000);
    expect(renew).toHaveBeenCalledTimes(1);
  });

  it("reschedules at half the new lifetime", async () => {
    login(3_600_000);
    await vi.advanceTimersByTimeAsync(0);
    // Renewals issue tokens with a fresh lifetime: expiry must be computed at call time, not preset.
    renew.mockImplementation(async () => ({ token: "t2", expireAt: new Date(Date.now() + 3_600_000).toISOString() }));

    await vi.advanceTimersByTimeAsync(1_800_000);
    expect(renew).toHaveBeenCalledTimes(1);

    await vi.advanceTimersByTimeAsync(1_799_000);
    expect(renew).toHaveBeenCalledTimes(1);

    await vi.advanceTimersByTimeAsync(1_000);
    expect(renew).toHaveBeenCalledTimes(2);
  });

  it("renewal replaces token and expiry", async () => {
    login(100_000);
    await vi.advanceTimersByTimeAsync(0);
    const nextExpireAt = Date.now() + 3_600_000;
    renew.mockResolvedValue({ token: "t2", expireAt: new Date(nextExpireAt).toISOString() });

    await vi.advanceTimersByTimeAsync(80_000);

    expect(useAuthStore().token).toBe("t2");
    expect(useAuthStore().expireAt).toBe(nextExpireAt);
  });

  it("retryable renewal failure keeps login, retries in 30s", async () => {
    login(3_600_000);
    await vi.advanceTimersByTimeAsync(0);
    renew.mockRejectedValueOnce({ code: "NETWORK_ERROR", message: "network", domain: "transport", retryable: true });

    await vi.advanceTimersByTimeAsync(1_800_000);
    expect(renew).toHaveBeenCalledTimes(1);
    expect(useAuthStore().isLoggedIn).toBe(true);

    renew.mockResolvedValue({ token: "t2", expireAt: new Date(Date.now() + 3_600_000).toISOString() });
    await vi.advanceTimersByTimeAsync(30_000);
    expect(renew).toHaveBeenCalledTimes(2);
    expect(useAuthStore().token).toBe("t2");
  });

  it("retries back off exponentially (30s -> 60s)", async () => {
    login(3_600_000);
    await vi.advanceTimersByTimeAsync(0);
    renew.mockRejectedValue({ code: "NETWORK_ERROR", message: "network", domain: "transport", retryable: true });

    await vi.advanceTimersByTimeAsync(1_800_000);
    expect(renew).toHaveBeenCalledTimes(1);

    // First retry waits 30s.
    await vi.advanceTimersByTimeAsync(30_000);
    expect(renew).toHaveBeenCalledTimes(2);

    // Second retry doubles to 60s.
    await vi.advanceTimersByTimeAsync(59_000);
    expect(renew).toHaveBeenCalledTimes(2);
    await vi.advanceTimersByTimeAsync(1_000);
    expect(renew).toHaveBeenCalledTimes(3);
  });

  it("429 renewal failure: no logout, retries", async () => {
    login(3_600_000);
    await vi.advanceTimersByTimeAsync(0);
    renew
      .mockRejectedValueOnce({ code: "RATE_LIMITED", message: "slow down", domain: "business", retryable: false })
      .mockResolvedValueOnce({ token: "t2", expireAt: new Date(Date.now() + 3_600_000).toISOString() });

    await vi.advanceTimersByTimeAsync(1_800_000);
    expect(renew).toHaveBeenCalledTimes(1);
    expect(useAuthStore().token).toBe("t1");

    await vi.advanceTimersByTimeAsync(30_000);
    expect(renew).toHaveBeenCalledTimes(2);
    expect(useAuthStore().token).toBe("t2");
  });

  it("5xx renewal failure: keeps session, retries", async () => {
    login(3_600_000);
    await vi.advanceTimersByTimeAsync(0);
    renew.mockRejectedValueOnce({
      code: "HTTP_SERVER_ERROR",
      message: "boom",
      domain: "transport",
      retryable: false,
      httpStatus: 500,
    });

    await vi.advanceTimersByTimeAsync(1_800_000);
    expect(useAuthStore().token).toBe("t1");

    await vi.advanceTimersByTimeAsync(30_000);
    expect(renew).toHaveBeenCalledTimes(2);
  });

  it("401 renewal: logs out immediately", async () => {
    login(3_600_000);
    await vi.advanceTimersByTimeAsync(0);
    renew.mockRejectedValueOnce({
      code: "AUTH_EXPIRED",
      message: "expired",
      domain: "transport",
      retryable: false,
      httpStatus: 401,
    });

    await vi.advanceTimersByTimeAsync(1_800_000);
    expect(useAuthStore().token).toBeNull();

    await vi.advanceTimersByTimeAsync(120_000);
    expect(renew).toHaveBeenCalledTimes(1);
  });

  it("non-retryable renewal failure: logs out", async () => {
    login(3_600_000);
    await vi.advanceTimersByTimeAsync(0);
    renew.mockRejectedValueOnce({ code: "ACCOUNT_NOT_FOUND", message: "gone", domain: "business", retryable: false });

    await vi.advanceTimersByTimeAsync(1_800_000);
    expect(renew).toHaveBeenCalledTimes(1);
    expect(useAuthStore().token).toBeNull();

    await vi.advanceTimersByTimeAsync(120_000);
    expect(renew).toHaveBeenCalledTimes(1);
  });

  it("no expiry -> no renewal scheduled", async () => {
    useAuthStore().setSession("Fake alice", { projectId: "" } as never, undefined, true, "alice");
    await vi.advanceTimersByTimeAsync(0);

    await vi.advanceTimersByTimeAsync(3_600_000);

    expect(renew).not.toHaveBeenCalled();
  });

  it("logout cancels the timer", async () => {
    login(100_000);
    await vi.advanceTimersByTimeAsync(0);

    useAuthStore().logout();
    await vi.advanceTimersByTimeAsync(0);
    await vi.advanceTimersByTimeAsync(100_000);

    expect(renew).not.toHaveBeenCalled();
  });

  it("logout before renewal returns -> drops result", async () => {
    login(100_000);
    await vi.advanceTimersByTimeAsync(0);
    const auth = useAuthStore();
    let resolveRenew!: (value: { token: string; expireAt: string }) => void;
    renew.mockReturnValueOnce(
      new Promise(resolve => {
        resolveRenew = resolve;
      }),
    );

    await vi.advanceTimersByTimeAsync(80_000);
    expect(renew).toHaveBeenCalledTimes(1);

    auth.logout();
    resolveRenew({ token: "t2", expireAt: new Date(Date.now() + 3_600_000).toISOString() });
    await vi.advanceTimersByTimeAsync(0);

    expect(auth.token).toBeNull();
  });

  it("token already expired at renewal -> logs out", async () => {
    login(1_000);
    await vi.advanceTimersByTimeAsync(0);

    await vi.advanceTimersByTimeAsync(1_000);

    expect(renew).not.toHaveBeenCalled();
    expect(useAuthStore().token).toBeNull();
  });

  it("invalid expiry -> no renewal", async () => {
    useAuthStore().setSession("t1", { projectId: "" } as never, Number.NaN, true, "alice");
    await vi.advanceTimersByTimeAsync(0);

    await vi.advanceTimersByTimeAsync(3_600_000);

    expect(renew).not.toHaveBeenCalled();
  });

  it("other tab renewal syncs token and expiry", async () => {
    login(100_000);
    await vi.advanceTimersByTimeAsync(0);
    const nextExpireAt = Date.now() + 7_200_000;

    storageEvent("libci-auth", JSON.stringify({ token: "remote", expireAt: nextExpireAt, username: "alice" }));

    expect(useAuthStore().token).toBe("remote");
    expect(useAuthStore().expireAt).toBe(nextExpireAt);
  });

  it("other tab session without expiry keeps local expiry", async () => {
    login(3_600_000);
    await vi.advanceTimersByTimeAsync(0);
    const kept = useAuthStore().expireAt;

    storageEvent("libci-auth", JSON.stringify({ token: "remote", username: "alice" }));

    expect(useAuthStore().token).toBe("remote");
    expect(useAuthStore().expireAt).toBe(kept);

    renew.mockResolvedValue({ token: "t3", expireAt: new Date(Date.now() + 3_600_000).toISOString() });
    await vi.advanceTimersByTimeAsync(1_800_000);
    expect(renew).toHaveBeenCalledTimes(1);
  });

  it("other tab logout syncs logout", async () => {
    login(100_000);
    await vi.advanceTimersByTimeAsync(0);

    storageEvent("libci-auth", null);

    expect(useAuthStore().token).toBeNull();
  });

  it("other tab account switch logs out locally", async () => {
    login(100_000);
    await vi.advanceTimersByTimeAsync(0);

    const persisted = JSON.stringify({ token: "other", expireAt: Date.now() + 100_000, username: "bob" });
    localStorage.setItem("libci-auth", persisted);
    storageEvent("libci-auth", persisted);

    expect(useAuthStore().token).toBeNull();
    // The other tab just wrote this key; mirroring the logout must not delete its new session.
    expect(localStorage.getItem("libci-auth")).toContain("other");
  });

  it("adopting other tab session fires reload hook", async () => {
    login(100_000);
    await vi.advanceTimersByTimeAsync(0);
    const adopted = vi.fn();
    setSessionAdoptedHook(adopted);

    storageEvent("libci-auth", JSON.stringify({ token: "remote", expireAt: Date.now() + 200_000, username: "alice" }));

    expect(useAuthStore().token).toBe("remote");
    expect(adopted).toHaveBeenCalledOnce();
    setSessionAdoptedHook(null);
  });

  it("storage events for other keys ignored", async () => {
    login(100_000);
    await vi.advanceTimersByTimeAsync(0);

    storageEvent("other-key", JSON.stringify({ token: "x" }));

    expect(useAuthStore().token).toBe("t1");
  });

  it("renew while logged out -> no request", async () => {
    await useSessionStore().renew();

    expect(renew).not.toHaveBeenCalled();
  });

  it("renewal missing token/expiry -> keeps session, retries", async () => {
    login(3_600_000);
    await vi.advanceTimersByTimeAsync(0);
    renew.mockResolvedValueOnce({ token: "t2" } as unknown as AuthTokenVO);
    renew.mockResolvedValue({ token: "t3", expireAt: new Date(Date.now() + 3_600_000).toISOString() });

    await vi.advanceTimersByTimeAsync(1_800_000);
    expect(useAuthStore().token).toBe("t1");

    await vi.advanceTimersByTimeAsync(30_000);
    expect(renew).toHaveBeenCalledTimes(2);
    expect(useAuthStore().token).toBe("t3");
  });
});
