/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { AxiosInstance, AxiosRequestConfig, AxiosResponse } from "axios";
import type { ApiEnvelope, Pageable } from "@/shared/contract";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { createHttpProvider } from "@/shared/http/provider";

const mocks = vi.hoisted(() => ({ request: vi.fn() }));

vi.mock("@/shared/http/client", () => ({
  getAxiosInstance: () => ({ request: mocks.request }) as unknown as AxiosInstance,
}));

vi.mock("@/shared/i18n", async () => {
  const { mockSharedI18n } = await import("@/test-utils/i18n");
  return mockSharedI18n();
});

function envelope<T>(data: T, success = true): AxiosResponse<ApiEnvelope<T>> {
  return {
    data: {
      success,
      code: success ? "OK" : "BIZ_ERR",
      timestamp: "0",
      message: "msg",
      data,
    },
  } as AxiosResponse<ApiEnvelope<T>>;
}

function lastConfig(): AxiosRequestConfig {
  return mocks.request.mock.calls.at(-1)![0] as AxiosRequestConfig;
}

describe("shared/http/provider（HTTP 数据提供者）", () => {
  beforeEach(() => {
    mocks.request.mockReset();
    mocks.request.mockResolvedValue(envelope({ ok: true }));
  });

  it("read 默认 GET，路径占位展开、未匹配参数沉淀为 query", async () => {
    const provider = createHttpProvider<unknown>({ url: "/projects/{id}/repos/{*slug}" });
    await provider.read({ params: { id: 7, slug: "a/b", q: "x", empty: undefined } }).toPromise();

    const cfg = lastConfig();
    expect(cfg.method).toBe("GET");
    expect(cfg.url).toBe("/projects/7/repos/a/b");
    expect(cfg.params).toEqual({ q: "x" });
  });

  it("read 的 page 经 pageToQuery 合并进 params（sort 全量）", async () => {
    const provider = createHttpProvider<unknown>({ url: "/jobs" });
    const page: Pageable = { page: 2, size: 20, order: "desc", sort: ["createdAt", "id"] };
    await provider.read({ page }).toPromise();

    expect(lastConfig().params).toEqual({ page: 2, size: 20, order: "desc", sort: ["createdAt", "id"] });
  });

  it("read 无参数时不带 params 与 data", async () => {
    const provider = createHttpProvider<unknown>({ url: "/jobs" });
    await provider.read().toPromise();

    const cfg = lastConfig();
    expect(cfg.params).toBeUndefined();
    expect(cfg.data).toBeUndefined();
  });

  it("spec.method 覆盖 read 的默认 GET", async () => {
    const provider = createHttpProvider<unknown>({ url: "/search", method: "POST" });
    await provider.read({ body: { q: 1 } }).toPromise();
    expect(lastConfig().method).toBe("POST");
  });

  it("write 按 kind 映射方法，并把 id 注入 params", async () => {
    const provider = createHttpProvider<unknown>({ url: "/repos" });
    const kinds = [
      ["create", "POST"],
      ["update", "PUT"],
      ["patch", "PATCH"],
      ["remove", "DELETE"],
    ] as const;

    for (const [kind, method] of kinds) {
      await provider.write({ kind, id: 42, params: { force: true } }).toPromise();
      const cfg = lastConfig();
      expect(cfg.method).toBe(method);
      expect(cfg.params).toEqual({ force: true, id: 42 });
    }
  });

  it("write 的 id 命中路径占位时展开进 URL，不再重复进 query", async () => {
    const provider = createHttpProvider<unknown>({ url: "/repos/{id}" });
    await provider.write({ kind: "update", id: 42 }).toPromise();

    const cfg = lastConfig();
    expect(cfg.url).toBe("/repos/42");
    expect(cfg.params).toBeUndefined();
  });

  it("write 不带 id 时不凭空注入 id 参数", async () => {
    const provider = createHttpProvider<unknown>({ url: "/repos" });
    await provider.write({ kind: "create", body: { name: "r" } }).toPromise();

    expect(lastConfig().params).toBeUndefined();
  });

  it("body 仅对非 GET/DELETE 生效", async () => {
    const provider = createHttpProvider<unknown>({ url: "/x" });
    await provider.write({ kind: "update", body: { a: 1 } }).toPromise();
    expect(lastConfig().data).toEqual({ a: 1 });

    await provider.write({ kind: "remove", body: { a: 1 } }).toPromise();
    expect(lastConfig().data).toBeUndefined();

    await provider.read({ body: { a: 1 } }).toPromise();
    expect(lastConfig().data).toBeUndefined();
  });

  it("body 为 undefined 时不设置 data 字段", async () => {
    const provider = createHttpProvider<unknown>({ url: "/x" });
    await provider.write({ kind: "create" }).toPromise();
    expect(lastConfig().data).toBeUndefined();
  });

  it("signal 经 DataQuery 透传给 axios config", async () => {
    const provider = createHttpProvider<unknown>({ url: "/x" });
    const controller = new AbortController();
    await provider.read({ signal: controller.signal }).toPromise();
    expect(lastConfig().signal).toBe(controller.signal);
  });

  it("信封 success=true → 解包出 data", async () => {
    const provider = createHttpProvider<{ ok: boolean }>({ url: "/x" });
    await expect(provider.read().toPromise()).resolves.toEqual({ ok: true });
  });

  it("信封 success=false → 抛业务错误（携带信封 code）", async () => {
    mocks.request.mockResolvedValue(envelope(null, false));
    const provider = createHttpProvider<unknown>({ url: "/x" });
    await expect(provider.read().toPromise()).rejects.toMatchObject({
      code: "BIZ_ERR",
      domain: "business",
    });
  });
});
