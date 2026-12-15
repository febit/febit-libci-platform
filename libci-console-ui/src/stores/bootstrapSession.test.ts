/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { AccountVO } from "@/api/schema";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { UserApi } from "@/api";
import { fromPromise } from "@/shared/source";

import { toMemberCodes } from "@/domain/permission";
import { useAuthStore } from "@/stores/auth";
import { bootstrapSession } from "@/stores/bootstrapSession";
import { usePermissionStore } from "@/stores/permission";
import { useRealtimeStore } from "@/stores/realtime";
import { useUserStore } from "@/stores/user";
import { setupPinia } from "@/test-utils/pinia";

import { stubLocalStorage } from "@/test/localStorage";

vi.mock("@/api", () => ({
  UserApi: {
    permissions: vi.fn(),
    me: vi.fn(),
  },
}));

vi.mock("@/stores/realtime", () => ({
  useRealtimeStore: vi.fn(),
}));

function me(over: Partial<AccountVO> = {}): AccountVO {
  return {
    id: 1,
    username: "alice",
    displayName: "Alice",
    status: "ACTIVE",
    kind: "USER",
    avatarRevision: 0,
    createdAt: "2026-01-01T00:00:00Z",
    updatedAt: "2026-01-01T00:00:00Z",
    createdBy: "system",
    updatedBy: "system",
    ...over,
  };
}

describe("stores/bootstrapSession", () => {
  let connect: ReturnType<typeof vi.fn>;

  beforeEach(() => {
    stubLocalStorage();
    setupPinia();
    vi.clearAllMocks();
    connect = vi.fn();
    vi.mocked(useRealtimeStore).mockReturnValue({ connect, disconnect: vi.fn() } as never);
    useAuthStore().setSession("token-1", { projectId: "" } as never, Date.now() + 60_000, true, "alice");
  });

  it("runs permissions + me, sets initialized and connects realtime", async () => {
    vi.mocked(UserApi.permissions).mockResolvedValue(["a", "b"]);
    vi.mocked(UserApi.me).mockResolvedValue(me());

    await bootstrapSession();

    expect(UserApi.permissions).toHaveBeenCalledOnce();
    expect(UserApi.me).toHaveBeenCalledOnce();
    expect(Array.from(usePermissionStore().codes).sort()).toEqual(["perm:a", "perm:b"]);
    expect(useUserStore().profile?.username).toBe("alice");
    expect(useAuthStore().initialized).toBe(true);
    expect(connect).toHaveBeenCalledOnce();
  });

  it("both requests fail -> no init, no data, realtime still connects", async () => {
    vi.mocked(UserApi.permissions).mockRejectedValue(new Error("401"));
    vi.mocked(UserApi.me).mockRejectedValue(new Error("401"));

    await bootstrapSession();
    expect(useAuthStore().initialized).toBe(false);
    expect(usePermissionStore().codes.size).toBe(0);
    expect(useUserStore().profile).toBeNull();
    expect(connect).toHaveBeenCalledOnce();
  });

  it("me fails -> permissions land, no init, realtime connects", async () => {
    vi.mocked(UserApi.permissions).mockResolvedValue(["a"]);
    vi.mocked(UserApi.me).mockRejectedValue(new Error("500"));

    await bootstrapSession();
    // A partial success must still land, or the UI silently renders as unauthorized.
    expect(Array.from(usePermissionStore().codes)).toEqual(["perm:a"]);
    expect(useUserStore().profile).toBeNull();
    expect(useAuthStore().initialized).toBe(false);
    expect(connect).toHaveBeenCalledOnce();
  });

  it("permissions fail -> profile lands, codes empty", async () => {
    vi.mocked(UserApi.permissions).mockRejectedValue(new Error("500"));
    vi.mocked(UserApi.me).mockResolvedValue(me());

    await bootstrapSession();
    expect(usePermissionStore().codes.size).toBe(0);
    expect(useUserStore().profile?.username).toBe("alice");
    expect(useAuthStore().initialized).toBe(false);
    expect(connect).toHaveBeenCalledOnce();
  });

  it("codes merge with existing codes (Set semantics)", async () => {
    usePermissionStore().setCodes(toMemberCodes(["a"]));
    vi.mocked(UserApi.permissions).mockResolvedValue(["a"]);
    vi.mocked(UserApi.me).mockResolvedValue(me());

    await bootstrapSession();

    expect(Array.from(usePermissionStore().codes).sort()).toEqual(["perm:a"]);
    expect(useAuthStore().initialized).toBe(true);
  });

  it("empty permissions -> still initializes", async () => {
    vi.mocked(UserApi.permissions).mockResolvedValue([]);
    vi.mocked(UserApi.me).mockResolvedValue(me());

    await bootstrapSession();

    expect(usePermissionStore().codes.size).toBe(0);
    expect(useAuthStore().initialized).toBe(true);
    expect(connect).toHaveBeenCalledOnce();
  });

  it("realtime.connect throw is swallowed", async () => {
    vi.mocked(UserApi.permissions).mockResolvedValue(["a"]);
    vi.mocked(UserApi.me).mockResolvedValue(me());
    connect.mockImplementation(() => {
      throw new Error("ws down");
    });

    await expect(bootstrapSession()).resolves.toBeUndefined();
    expect(connect).toHaveBeenCalledOnce();
    expect(useAuthStore().initialized).toBe(true);
  });

  it("session switched before return -> old snapshot dropped", async () => {
    let resolveMe!: (v: AccountVO) => void;
    vi.mocked(UserApi.permissions).mockResolvedValue(["a"]);
    vi.mocked(UserApi.me).mockImplementation(() => fromPromise(new Promise(r => (resolveMe = r))));

    const pending = bootstrapSession();
    useAuthStore().setSession("token-2", { projectId: "" } as never, Date.now() + 60_000, true, "bob");
    resolveMe(me({ id: 2, username: "bob" }));
    await pending;

    expect(usePermissionStore().codes.size).toBe(0);
    expect(useUserStore().profile).toBeNull();
    expect(useAuthStore().initialized).toBe(false);
    expect(connect).not.toHaveBeenCalled();
  });

  it("concurrent bootstrap for same token -> one fetch", async () => {
    let resolvePerms!: (v: string[]) => void;
    let resolveMe!: (v: AccountVO) => void;
    vi.mocked(UserApi.permissions).mockImplementation(() => fromPromise(new Promise(r => (resolvePerms = r))));
    vi.mocked(UserApi.me).mockImplementation(() => fromPromise(new Promise(r => (resolveMe = r))));

    const first = bootstrapSession();
    expect(bootstrapSession()).toBe(first);

    resolvePerms(["a"]);
    resolveMe(me());
    await first;

    expect(UserApi.permissions).toHaveBeenCalledOnce();
    expect(UserApi.me).toHaveBeenCalledOnce();
  });
});
