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
    it("records token / expireAt / memberCtx / username", () => {
      const s = useAuthStore();
      const ctx = { projectId: "1" } as never;
      s.setSession("tok", ctx, Date.now() + 10_000, false, "alice");
      expect(s.token).toBe("tok");
      expect(s.expireAt).not.toBeNull();
      expect(s.memberCtx).toEqual({ projectId: "1" });
      expect(s.username).toBe("alice");
    });

    it("persistEnabled is per-instance", () => {
      const first = useAuthStore();
      first.setSession("tok", { projectId: "1" } as never, undefined, true);
      expect(first.persistEnabled).toBe(true);

      first.logout();
      expect(first.persistEnabled).toBe(false);

      // A fresh root allows persistence by default, unaffected by the previous instance.
      setupPinia();
      expect(useAuthStore().persistEnabled).toBe(true);
    });

    it("remember=false -> no localStorage write", () => {
      const s = useAuthStore();
      s.setSession("tok", { projectId: "1" } as never, Date.now() + 10_000, false, "alice");
      expect(localStorage.getItem("libci-auth")).toBeNull();
    });

    it("remember=false keeps other tabs' sessions", () => {
      localStorage.setItem("libci-auth", JSON.stringify({ token: "other", expireAt: 1, username: "bob" }));
      const s = useAuthStore();
      s.setSession("tok", { projectId: "1" } as never, Date.now() + 10_000, false, "alice");
      expect(localStorage.getItem("libci-auth")).toContain("other");
    });

    it("remember=true starts session", () => {
      const s = useAuthStore();
      s.setSession("tok", { projectId: "1" } as never, Date.now() + 10_000, true, "alice");
      expect(s.token).toBe("tok");
    });
  });

  describe("expiry and login state", () => {
    it("isExpired: true past expireAt, false for null", () => {
      const s = useAuthStore();
      s.setSession("tok", { projectId: "1" } as never, Date.now() - 1000);
      expect(s.isExpired).toBe(true);
      s.setSession("tok", { projectId: "1" } as never, undefined);
      expect(s.isExpired).toBe(false);
    });

    it("isLoggedIn: true with valid token", () => {
      const s = useAuthStore();
      expect(s.isLoggedIn).toBe(false);
      s.setSession("tok", { projectId: "1" } as never, Date.now() + 10_000);
      expect(s.isLoggedIn).toBe(true);
      s.setSession("tok", { projectId: "1" } as never, Date.now() - 1000);
      expect(s.isLoggedIn).toBe(false);
    });

    it("long expiry scheduled in segments beyond setTimeout cap", () => {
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

    it("expires at deadline, recovers on renewal", () => {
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
    it("missing remote expiry keeps local value", () => {
      const s = useAuthStore();
      const at = Date.now() + 60_000;
      s.setSession("t1", { projectId: "1" } as never, at, true, "alice");

      s.applyRemoteSession("t2", undefined, "alice");

      expect(s.token).toBe("t2");
      expect(s.expireAt).toBe(at);
      expect(s.isLoggedIn).toBe(true);
    });

    it("missing remote expiry with stale local -> clears expiry", () => {
      const s = useAuthStore();
      s.setSession("t1", { projectId: "1" } as never, Date.now() - 1_000, true, "alice");
      expect(s.isExpired).toBe(true);

      s.applyRemoteSession("t2", undefined, "alice");

      expect(s.expireAt).toBeNull();
      expect(s.isExpired).toBe(false);
      expect(s.isLoggedIn).toBe(true);
    });

    it("remote expiry wins", () => {
      const s = useAuthStore();
      s.setSession("t1", { projectId: "1" } as never, Date.now() + 60_000, true, "alice");
      const remoteAt = Date.now() + 7_200_000;

      s.applyRemoteSession("t2", remoteAt, "alice");

      expect(s.expireAt).toBe(remoteAt);
    });
  });

  describe("isAdmin", () => {
    it("depends on perm:libci:any:admin code", () => {
      const s = useAuthStore();
      const perm = usePermissionStore();
      expect(s.isAdmin).toBe(false);
      perm.setCodes([c("perm:libci:any:admin")]);
      expect(s.isAdmin).toBe(true);
    });
  });

  describe("logout", () => {
    it("clears session, permissions, user, persistence", () => {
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

    it("logout clears credential drafts and Git leftovers", () => {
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

    it("logout before login -> no throw, stays empty", () => {
      const s = useAuthStore();
      const perm = usePermissionStore();
      const user = useUserStore();
      expect(() => s.logout()).not.toThrow();
      expect(s.token).toBeNull();
      expect(perm.codes.size).toBe(0);
      expect(user.profile).toBeNull();
      expect(localStorage.getItem("libci-auth")).toBeNull();
    });

    it("logout is idempotent", () => {
      const s = useAuthStore();
      s.setSession("tok", { projectId: "1" } as never, Date.now() + 10_000, false, "alice");
      expect(() => {
        s.logout();
        s.logout();
      }).not.toThrow();
      expect(s.token).toBeNull();
    });
  });

  describe("setSession details", () => {
    it("no name -> username null", () => {
      const s = useAuthStore();
      s.setSession("tok", { projectId: "1" } as never, Date.now() + 10_000, false);
      expect(s.username).toBeNull();
    });

    it("second call overwrites session", () => {
      const s = useAuthStore();
      s.setSession("t1", { projectId: "1" } as never, Date.now() + 10_000, false, "a");
      s.setSession("t2", { projectId: "2" } as never, Date.now() + 10_000, false, "b");
      expect(s.token).toBe("t2");
      expect(s.username).toBe("b");
    });

    it("isExpired boundary: expireAt equal to now is expired", () => {
      const s = useAuthStore();
      const now = Date.now();
      s.setSession("tok", { projectId: "1" } as never, now);
      expect(s.isExpired).toBe(true);
    });
  });

  it("initial state is empty", () => {
    const s = useAuthStore();
    expect(s.token).toBeNull();
    expect(s.username).toBeNull();
    expect(s.memberCtx).toBeNull();
    expect(s.isLoggedIn).toBe(false);
    expect(s.isAdmin).toBe(false);
  });
});
