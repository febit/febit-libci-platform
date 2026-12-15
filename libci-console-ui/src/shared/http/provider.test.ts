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

describe("shared/http/provider (HTTP data provider)", () => {
  beforeEach(() => {
    mocks.request.mockReset();
    mocks.request.mockResolvedValue(envelope({ ok: true }));
  });

  it("read defaults to GET, expands path placeholders, unmatched params go to query", async () => {
    const provider = createHttpProvider<unknown>({ url: "/projects/{id}/repos/{*slug}" });
    await provider.read({ params: { id: 7, slug: "a/b", q: "x", empty: undefined } }).toPromise();

    const cfg = lastConfig();
    expect(cfg.method).toBe("GET");
    expect(cfg.url).toBe("/projects/7/repos/a/b");
    expect(cfg.params).toEqual({ q: "x" });
  });

  it("read page merged into params via pageToQuery (sort in full)", async () => {
    const provider = createHttpProvider<unknown>({ url: "/jobs" });
    const page: Pageable = { page: 2, size: 20, order: "desc", sort: ["createdAt", "id"] };
    await provider.read({ page }).toPromise();

    expect(lastConfig().params).toEqual({ page: 2, size: 20, order: "desc", sort: ["createdAt", "id"] });
  });

  it("read with no args sends no params or data", async () => {
    const provider = createHttpProvider<unknown>({ url: "/jobs" });
    await provider.read().toPromise();

    const cfg = lastConfig();
    expect(cfg.params).toBeUndefined();
    expect(cfg.data).toBeUndefined();
  });

  it("spec.method overrides read default GET", async () => {
    const provider = createHttpProvider<unknown>({ url: "/search", method: "POST" });
    await provider.read({ body: { q: 1 } }).toPromise();
    expect(lastConfig().method).toBe("POST");
  });

  it("write maps method by kind and injects id into params", async () => {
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

  it("write id matching path placeholder expands into URL, not duplicated in query", async () => {
    const provider = createHttpProvider<unknown>({ url: "/repos/{id}" });
    await provider.write({ kind: "update", id: 42 }).toPromise();

    const cfg = lastConfig();
    expect(cfg.url).toBe("/repos/42");
    expect(cfg.params).toBeUndefined();
  });

  it("write without id does not inject id param", async () => {
    const provider = createHttpProvider<unknown>({ url: "/repos" });
    await provider.write({ kind: "create", body: { name: "r" } }).toPromise();

    expect(lastConfig().params).toBeUndefined();
  });

  it("body applies only to non-GET/DELETE", async () => {
    const provider = createHttpProvider<unknown>({ url: "/x" });
    await provider.write({ kind: "update", body: { a: 1 } }).toPromise();
    expect(lastConfig().data).toEqual({ a: 1 });

    await provider.write({ kind: "remove", body: { a: 1 } }).toPromise();
    expect(lastConfig().data).toBeUndefined();

    await provider.read({ body: { a: 1 } }).toPromise();
    expect(lastConfig().data).toBeUndefined();
  });

  it("undefined body does not set data field", async () => {
    const provider = createHttpProvider<unknown>({ url: "/x" });
    await provider.write({ kind: "create" }).toPromise();
    expect(lastConfig().data).toBeUndefined();
  });

  it("signal passed through DataQuery to axios config", async () => {
    const provider = createHttpProvider<unknown>({ url: "/x" });
    const controller = new AbortController();
    await provider.read({ signal: controller.signal }).toPromise();
    expect(lastConfig().signal).toBe(controller.signal);
  });

  it("envelope success=true -> unwraps data", async () => {
    const provider = createHttpProvider<{ ok: boolean }>({ url: "/x" });
    await expect(provider.read().toPromise()).resolves.toEqual({ ok: true });
  });

  it("envelope success=false -> throws business error with envelope code", async () => {
    mocks.request.mockResolvedValue(envelope(null, false));
    const provider = createHttpProvider<unknown>({ url: "/x" });
    await expect(provider.read().toPromise()).rejects.toMatchObject({
      code: "BIZ_ERR",
      domain: "business",
    });
  });
});
