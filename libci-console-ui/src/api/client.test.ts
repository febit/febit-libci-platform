/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { AxiosResponse, InternalAxiosRequestConfig } from "axios";
import type { AppError } from "@/shared/contract";
import { brand } from "@/shared/contract";
import { beforeEach, describe, expect, it } from "vitest";
import { http, parseRetryAfterMs } from "@/api/client";
import i18n from "@/shared/i18n";
import { useAuthStore } from "@/stores/auth";
import { usePreferencesStore } from "@/stores/preferences";
import { setupPinia } from "@/test-utils/pinia";

function probe(): Promise<string | undefined> {
  return new Promise((resolve, reject) => {
    http
      .get("/__locale_probe__", {
        adapter: async config => {
          const value = (config.headers.get?.("Accept-Language")
            ?? (config.headers as Record<string, unknown>)["Accept-Language"]) as string | undefined;
          const res = {
            data: {},
            status: 200,
            statusText: "OK",
            headers: {},
            config,
          } as AxiosResponse;
          resolve(value);
          return res;
        },
      })
      .catch(reject);
  });
}

describe("api/client request interceptor", () => {
  beforeEach(() => {
    setupPinia();
  });

  it("writes standard Accept-Language header from current locale", async () => {
    usePreferencesStore().locale = "en-US";
    expect(await probe()).toBe("en-US");
  });

  it("reflects locale changes (read at request time, not cached)", async () => {
    const prefs = usePreferencesStore();
    prefs.locale = "zh-CN";
    expect(await probe()).toBe("zh-CN");
    prefs.locale = "en-US";
    expect(await probe()).toBe("en-US");
  });
});

function unauthorized(code: string, message: string) {
  return (config: InternalAxiosRequestConfig) =>
    Promise.reject({
      isAxiosError: true,
      config,
      response: {
        status: 401,
        statusText: "Unauthorized",
        data: { success: false, code, message },
        headers: {},
        config,
      },
    });
}

describe("api/client 401 handling", () => {
  beforeEach(() => {
    setupPinia();
    window.history.pushState({}, "", "/-/sign-in");
  });

  it("login failure (no auth) -> auth failed, no session expiry rewrite, no session clear", async () => {
    const err = (await http
      .post("/auth/login", {}, { adapter: unauthorized("UNAUTHORIZED", "Invalid username or incorrect password") })
      .catch(e => e)) as AppError;

    expect(err.code).toBe("UNAUTHORIZED");
    expect(err.message).toBe(i18n.global.t("error.UNAUTHORIZED"));
    expect(useAuthStore().token).toBeNull();
  });

  it("authenticated 401 -> session expiry: clears session and throws AUTH_EXPIRED", async () => {
    const auth = useAuthStore();
    auth.setSession("token-1", brand<{ projectId: string }, "MemberCtx">({ projectId: "" }), Date.now() + 60_000, true);

    const err = (await http
      .get("/v1/projects", { adapter: unauthorized("INVALID_TOKEN", "Invalid token") })
      .catch(e => e)) as AppError;

    expect(err.message).toBe(i18n.global.t("error.AUTH_EXPIRED"));
    expect(auth.token).toBeNull();
  });

  it.each(["GITLAB_TOKEN_INVALID", "GITEA_TOKEN_INVALID"])(
    "delegate token 401 (%s) -> keeps platform login, preserves upstream error code",
    async code => {
      const auth = useAuthStore();
      auth.setSession(
        "token-1",
        brand<{ projectId: string }, "MemberCtx">({ projectId: "" }),
        Date.now() + 60_000,
        true,
      );

      const err = (await http
        .get("/v1/projects/1/repos/search", { adapter: unauthorized(code, "Invalid delegate token") })
        .catch(e => e)) as AppError;

      expect(err.code).toBe(code);
      expect(auth.token).toBe("token-1");
    },
  );
});

describe("api/client error message extraction", () => {
  it("error takes priority over message", async () => {
    const err = (await http
      .get("/v1/projects", {
        adapter: config =>
          Promise.reject({
            isAxiosError: true,
            config,
            response: {
              status: 500,
              statusText: "Server Error",
              data: { error: "backend-error", message: "wrapper-message" },
              headers: {},
              config,
            },
          }),
      })
      .catch(e => e)) as AppError;

    expect(err.message).toBe("backend-error");
  });
});

describe("api/client parseRetryAfterMs", () => {
  const now = Date.parse("2026-10-22T00:00:00Z");

  it("delta-seconds to milliseconds", () => {
    expect(parseRetryAfterMs("5")).toBe(5_000);
    expect(parseRetryAfterMs("0")).toBeNull();
    expect(parseRetryAfterMs("-3")).toBeNull();
  });

  it("http-date computed from current time difference", () => {
    expect(parseRetryAfterMs("Thu, 22 Oct 2026 00:00:10 GMT", now)).toBe(10_000);
    expect(parseRetryAfterMs("Thu, 22 Oct 2026 00:00:00 GMT", now + 5_000)).toBeNull();
  });

  it("unparseable and empty values fall back to null", () => {
    expect(parseRetryAfterMs(undefined)).toBeNull();
    expect(parseRetryAfterMs("")).toBeNull();
    expect(parseRetryAfterMs("soon")).toBeNull();
    expect(parseRetryAfterMs(["7"])).toBe(7_000);
  });

  it("clamps oversized values to avoid hanging requests", () => {
    expect(parseRetryAfterMs("86400")).toBe(30_000);
    expect(parseRetryAfterMs("Thu, 23 Oct 2026 00:00:00 GMT", now)).toBe(30_000);
  });
});
