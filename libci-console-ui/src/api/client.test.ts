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

describe("api/client 请求拦截器", () => {
  beforeEach(() => {
    setupPinia();
  });

  it("按当前 locale 写入标准 Accept-Language 头", async () => {
    usePreferencesStore().locale = "en-US";
    expect(await probe()).toBe("en-US");
  });

  it("切换 locale 后反映最新取值（请求时读取，非加载期缓存）", async () => {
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

describe("api/client 401 分流", () => {
  beforeEach(() => {
    setupPinia();
    window.history.pushState({}, "", "/-/sign-in");
  });

  it("登录失败（请求未带认证态）→ 认证失败，不改写为会话过期、不清登录态", async () => {
    const err = (await http
      .post("/auth/login", {}, { adapter: unauthorized("UNAUTHORIZED", "Invalid username or incorrect password") })
      .catch(e => e)) as AppError;

    expect(err.code).toBe("UNAUTHORIZED");
    expect(err.message).toBe(i18n.global.t("error.UNAUTHORIZED"));
    expect(useAuthStore().token).toBeNull();
  });

  it("带认证态的 401 → 仍按会话过期处理：清登录态并抛 AUTH_EXPIRED", async () => {
    const auth = useAuthStore();
    auth.setSession("token-1", brand<{ projectId: string }, "MemberCtx">({ projectId: "" }), Date.now() + 60_000, true);

    const err = (await http
      .get("/v1/projects", { adapter: unauthorized("INVALID_TOKEN", "Invalid token") })
      .catch(e => e)) as AppError;

    expect(err.message).toBe(i18n.global.t("error.AUTH_EXPIRED"));
    expect(auth.token).toBeNull();
  });

  it.each(["GITLAB_TOKEN_INVALID", "GITEA_TOKEN_INVALID"])(
    "delegate token 401 (%s) → 不清除平台登录态，保留上游错误码",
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

describe("api/client 错误消息提取", () => {
  it("error 与 message 同时存在时以 error 为准", async () => {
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

  it("delta-seconds 转毫秒", () => {
    expect(parseRetryAfterMs("5")).toBe(5_000);
    expect(parseRetryAfterMs("0")).toBeNull();
    expect(parseRetryAfterMs("-3")).toBeNull();
  });

  it("http-date 按与当前时间差计算", () => {
    expect(parseRetryAfterMs("Thu, 22 Oct 2026 00:00:10 GMT", now)).toBe(10_000);
    expect(parseRetryAfterMs("Thu, 22 Oct 2026 00:00:00 GMT", now + 5_000)).toBeNull();
  });

  it("不可解析与空值回退为 null", () => {
    expect(parseRetryAfterMs(undefined)).toBeNull();
    expect(parseRetryAfterMs("")).toBeNull();
    expect(parseRetryAfterMs("soon")).toBeNull();
    expect(parseRetryAfterMs(["7"])).toBe(7_000);
  });

  it("超大值夹紧上限，避免请求被挂起", () => {
    expect(parseRetryAfterMs("86400")).toBe(30_000);
    expect(parseRetryAfterMs("Thu, 23 Oct 2026 00:00:00 GMT", now)).toBe(30_000);
  });
});
