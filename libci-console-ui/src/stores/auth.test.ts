/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { beforeEach, describe, expect, it, vi } from "vitest";
import { useAuthStore } from "@/stores/auth";

import { usePermissionStore } from "@/stores/permission";
import { useUserStore } from "@/stores/user";
import { asMemberCode } from "@/test-utils/member-code";
import { setupPinia } from "@/test-utils/pinia";
import { stubLocalStorage } from "@/test/localStorage";

const c = asMemberCode;

vi.mock("@/stores/realtime", () => ({
  useRealtimeStore: () => ({ connect: vi.fn(), disconnect: vi.fn(), reauthenticate: vi.fn() }),
}));

describe("stores/auth", () => {
  beforeEach(() => {
    stubLocalStorage();
    setupPinia();
  });

  describe("setSession", () => {
    it("记录 token / expireAt / memberCtx / username", () => {
      const s = useAuthStore();
      const ctx = { projectId: "1" } as never;
      s.setSession("tok", ctx, Date.now() + 10_000, false, "alice");
      expect(s.token).toBe("tok");
      expect(s.expireAt).not.toBeNull();
      expect(s.memberCtx).toEqual({ projectId: "1" });
      expect(s.username).toBe("alice");
    });

    it("persistEnabled 是实例状态：另一个 pinia root 不继承本实例的 logout", () => {
      const first = useAuthStore();
      first.setSession("tok", { projectId: "1" } as never, undefined, true);
      expect(first.persistEnabled).toBe(true);

      first.logout();
      expect(first.persistEnabled).toBe(false);

      // A fresh root allows persistence by default, unaffected by the previous instance.
      setupPinia();
      expect(useAuthStore().persistEnabled).toBe(true);
    });

    it("remember=false 不写 localStorage", () => {
      const s = useAuthStore();
      s.setSession("tok", { projectId: "1" } as never, Date.now() + 10_000, false, "alice");
      expect(localStorage.getItem("libci-auth")).toBeNull();
    });

    it("remember=false 不删除其他标签页已持久化的会话", () => {
      localStorage.setItem("libci-auth", JSON.stringify({ token: "other", expireAt: 1, username: "bob" }));
      const s = useAuthStore();
      s.setSession("tok", { projectId: "1" } as never, Date.now() + 10_000, false, "alice");
      expect(localStorage.getItem("libci-auth")).toContain("other");
    });

    it("remember=true 建立会话（persist 由插件异步落盘）", () => {
      const s = useAuthStore();
      s.setSession("tok", { projectId: "1" } as never, Date.now() + 10_000, true, "alice");
      expect(s.token).toBe("tok");
    });
  });

  describe("过期与登录态", () => {
    it("isExpired：expireAt 过期为 true，null 为 false", () => {
      const s = useAuthStore();
      s.setSession("tok", { projectId: "1" } as never, Date.now() - 1000);
      expect(s.isExpired).toBe(true);
      s.setSession("tok", { projectId: "1" } as never, undefined);
      expect(s.isExpired).toBe(false);
    });

    it("isLoggedIn：有 token 且未过期为 true", () => {
      const s = useAuthStore();
      expect(s.isLoggedIn).toBe(false);
      s.setSession("tok", { projectId: "1" } as never, Date.now() + 10_000);
      expect(s.isLoggedIn).toBe(true);
      s.setSession("tok", { projectId: "1" } as never, Date.now() - 1000);
      expect(s.isLoggedIn).toBe(false);
    });

    it("超长有效期分段续排：超过 setTimeout 上限也不误判过期", () => {
      vi.useFakeTimers();
      try {
        const s = useAuthStore();
        const sixtyDays = 60 * 24 * 3_600_000;
        s.setSession("tok", { projectId: "1" } as never, Date.now() + sixtyDays);

        vi.advanceTimersByTime(2 ** 31 - 1); // one segment cap
        expect(s.isExpired).toBe(false);

        vi.advanceTimersByTime(sixtyDays - (2 ** 31 - 1));
        expect(s.isExpired).toBe(true);
      } finally {
        vi.useRealTimers();
      }
    });

    it("跨过到期点后自动失效，续期后恢复", () => {
      vi.useFakeTimers();
      try {
        const s = useAuthStore();
        s.setSession("tok", { projectId: "1" } as never, Date.now() + 10_000);
        expect(s.isExpired).toBe(false);

        vi.advanceTimersByTime(10_000);
        expect(s.isExpired).toBe(true);
        expect(s.isLoggedIn).toBe(false);

        s.updateToken("t2", Date.now() + 10_000);
        expect(s.isExpired).toBe(false);
        expect(s.isLoggedIn).toBe(true);
      } finally {
        vi.useRealTimers();
      }
    });
  });

  describe("applyRemoteSession", () => {
    it("远端缺过期时间：保留本页有效值（置 null 会让续期调度停摆）", () => {
      const s = useAuthStore();
      const at = Date.now() + 60_000;
      s.setSession("t1", { projectId: "1" } as never, at, true, "alice");

      s.applyRemoteSession("t2", undefined, "alice");

      expect(s.token).toBe("t2");
      expect(s.expireAt).toBe(at);
      expect(s.isLoggedIn).toBe(true);
    });

    it("远端缺过期时间且本页留存的已过期：退回无过期时间，不把新令牌锁在过期态", () => {
      const s = useAuthStore();
      s.setSession("t1", { projectId: "1" } as never, Date.now() - 1_000, true, "alice");
      expect(s.isExpired).toBe(true);

      s.applyRemoteSession("t2", undefined, "alice");

      expect(s.expireAt).toBeNull();
      expect(s.isExpired).toBe(false);
      expect(s.isLoggedIn).toBe(true);
    });

    it("远端带过期时间：以远端为准", () => {
      const s = useAuthStore();
      s.setSession("t1", { projectId: "1" } as never, Date.now() + 60_000, true, "alice");
      const remoteAt = Date.now() + 7_200_000;

      s.applyRemoteSession("t2", remoteAt, "alice");

      expect(s.expireAt).toBe(remoteAt);
    });
  });

  describe("isAdmin", () => {
    it("依赖 perm:libci:any:admin code", () => {
      const s = useAuthStore();
      const perm = usePermissionStore();
      expect(s.isAdmin).toBe(false);
      perm.setCodes([c("perm:libci:any:admin")]);
      expect(s.isAdmin).toBe(true);
    });
  });

  describe("logout", () => {
    it("清空本地会话、权限、用户并移除持久化", () => {
      const s = useAuthStore();
      const perm = usePermissionStore();
      const user = useUserStore();
      s.setSession("tok", { projectId: "1" } as never, Date.now() + 10_000, false, "alice");
      perm.setCodes([c("a")]);
      user.setProfile({ username: "alice" });
      s.initialized = true;

      s.logout();

      expect(s.token).toBeNull();
      expect(s.expireAt).toBeNull();
      expect(s.memberCtx).toBeNull();
      expect(s.username).toBeNull();
      expect(s.initialized).toBe(false);
      expect(perm.codes.size).toBe(0);
      expect(user.profile).toBeNull();
      expect(localStorage.getItem("libci-auth")).toBeNull();
    });

    it("logout 清理凭据草稿与两家 Git 会话残留，保留无关数据", () => {
      sessionStorage.clear();
      localStorage.setItem("libci:draft:v1:admin-account:new", JSON.stringify({ data: { password: "secret" } }));
      sessionStorage.setItem("libci.gitea.token.1", JSON.stringify({ accessToken: "tok" }));
      sessionStorage.setItem("libci.gitea.oauth.state1", JSON.stringify({ codeVerifier: "v" }));
      sessionStorage.setItem("libci.gitea.pendingLink", JSON.stringify({ gitInstanceId: "1" }));
      sessionStorage.setItem("libci.gitlab.token.1", JSON.stringify({ accessToken: "tok" }));
      sessionStorage.setItem("libci.gitlab.oauth.state1", JSON.stringify({ codeVerifier: "v" }));
      sessionStorage.setItem("libci.gitlab.pendingLink", JSON.stringify({ gitInstanceId: "1" }));
      sessionStorage.setItem("unrelated", "keep");

      useAuthStore().logout();

      expect(localStorage.getItem("libci:draft:v1:admin-account:new")).toBeNull();
      expect(sessionStorage.getItem("libci.gitea.token.1")).toBeNull();
      expect(sessionStorage.getItem("libci.gitea.oauth.state1")).toBeNull();
      expect(sessionStorage.getItem("libci.gitea.pendingLink")).toBeNull();
      expect(sessionStorage.getItem("libci.gitlab.token.1")).toBeNull();
      expect(sessionStorage.getItem("libci.gitlab.oauth.state1")).toBeNull();
      expect(sessionStorage.getItem("libci.gitlab.pendingLink")).toBeNull();
      expect(sessionStorage.getItem("unrelated")).toBe("keep");
    });

    it("logout 在尚未登录时调用不抛错，且保持空态", () => {
      const s = useAuthStore();
      const perm = usePermissionStore();
      const user = useUserStore();
      expect(() => s.logout()).not.toThrow();
      expect(s.token).toBeNull();
      expect(perm.codes.size).toBe(0);
      expect(user.profile).toBeNull();
      expect(localStorage.getItem("libci-auth")).toBeNull();
    });

    it("logout 可重复调用（幂等）", () => {
      const s = useAuthStore();
      s.setSession("tok", { projectId: "1" } as never, Date.now() + 10_000, false, "alice");
      expect(() => {
        s.logout();
        s.logout();
      }).not.toThrow();
      expect(s.token).toBeNull();
    });
  });

  describe("setSession 细节", () => {
    it("不传 name → username 为 null", () => {
      const s = useAuthStore();
      s.setSession("tok", { projectId: "1" } as never, Date.now() + 10_000, false);
      expect(s.username).toBeNull();
    });

    it("二次调用覆盖上一次会话", () => {
      const s = useAuthStore();
      s.setSession("t1", { projectId: "1" } as never, Date.now() + 10_000, false, "a");
      s.setSession("t2", { projectId: "2" } as never, Date.now() + 10_000, false, "b");
      expect(s.token).toBe("t2");
      expect(s.username).toBe("b");
    });

    it("isExpired 边界：expireAt 等于当前时刻即过期", () => {
      const s = useAuthStore();
      const now = Date.now();
      s.setSession("tok", { projectId: "1" } as never, now);
      expect(s.isExpired).toBe(true);
    });
  });

  it("初始状态为空：token/username/memberCtx 为 null，未登录、非管理员", () => {
    const s = useAuthStore();
    expect(s.token).toBeNull();
    expect(s.username).toBeNull();
    expect(s.memberCtx).toBeNull();
    expect(s.isLoggedIn).toBe(false);
    expect(s.isAdmin).toBe(false);
  });
});
