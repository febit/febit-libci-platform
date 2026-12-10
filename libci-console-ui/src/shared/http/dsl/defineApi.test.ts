/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { describe, expect, it, vi } from "vitest";

import { defineApi } from "@/shared/http/dsl/defineApi";

// Fake provider whose Source (.map / .toPromise) exposes the transform / _body / _decode wiring.
const { providers, fakeSource, RAW } = vi.hoisted(() => {
  const RAW = { n: 1 };
  const fakeSource = (v: unknown) => ({
    map: (fn: (d: unknown) => unknown) => fakeSource(fn(v)),
    toPromise: () => Promise.resolve(v),
  });
  const providers: Array<{ spec: unknown; readCall?: unknown; writeCall?: unknown }> = [];
  return { providers, fakeSource, RAW };
});

vi.mock("@/shared/http/provider", () => ({
  createHttpProvider: (spec: unknown) => {
    const p: {
      spec: unknown;
      readCall?: unknown;
      writeCall?: unknown;
      read?: (q: unknown) => unknown;
      write?: (op: unknown) => unknown;
    } = { spec };
    p.read = (q: unknown) => {
      p.readCall = q;
      return fakeSource(RAW);
    };
    p.write = (op: unknown) => {
      p.writeCall = op;
      return fakeSource(RAW);
    };
    providers.push(p);
    return p;
  },
}));

interface ReadResult {
  toPromise: () => Promise<unknown>;
}

type Api = Record<string, (args?: Record<string, unknown>) => unknown>;

interface ProviderCall {
  kind: string;
  params: unknown;
  body: unknown;
}

function providerByUrl(url: string) {
  return providers.find(p => (p.spec as Record<string, unknown>).url === url)!;
}

function ep(over: Record<string, unknown>): Record<string, unknown> {
  return { url: "/x", method: "GET", source: false, paged: false, ...over };
}

describe("defineApi", () => {
  it("passes through non-endpoint values unchanged", () => {
    const api = defineApi({ plain: 123, nested: { a: 1 } } as unknown as Api);
    expect(api.plain).toBe(123);
    expect(api.nested).toEqual({ a: 1 });
  });

  it("gET: applies _transform to params then wraps through decode", async () => {
    const api = defineApi({
      getThing: ep({
        url: "/getThing",
        method: "GET",
        _transform: { id: (v: unknown) => Number(v) },
        _decode: (v: unknown) => ({ ...(v as object), decoded: true }),
      }),
    } as unknown as Api);
    const src = api.getThing!({ id: "5" }) as ReadResult;
    const call = providerByUrl("/getThing").readCall as { params: unknown };
    expect(call.params).toEqual({ id: 5 });
    await expect(src.toPromise()).resolves.toEqual({ n: 1, decoded: true });
  });

  it("gET without decode/transform is a transparent pass-through", async () => {
    const api = defineApi({ getPlain: ep({ url: "/getPlain", method: "GET" }) } as unknown as Api);
    const src = api.getPlain!({ a: 1 }) as ReadResult;
    expect((providerByUrl("/getPlain").readCall as { params: unknown }).params).toEqual({ a: 1 });
    await expect(src.toPromise()).resolves.toEqual(RAW);
  });

  it("source endpoint (POST): threads body / page / params into a single read query", () => {
    const api = defineApi({
      listThings: ep({
        url: "/listThings",
        method: "POST",
        source: true,
        _body: (b: unknown) => ({ wrapped: b }),
        _transform: { q: (v: unknown) => `q:${v}` },
      }),
    } as unknown as Api);
    api.listThings!({ q: "x", body: { raw: 1 }, page: { page: 2, size: 10 } });
    const call = providerByUrl("/listThings").readCall as {
      params: unknown;
      page: unknown;
      body: unknown;
    };
    expect(call).toEqual({
      params: { q: "q:x" },
      page: { page: 2, size: 10 },
      body: { wrapped: { raw: 1 } },
    });
  });

  it("pOST maps to write kind 'create' and applies _body to the body", async () => {
    const api = defineApi({
      createThing: ep({
        url: "/createThing",
        method: "POST",
        _body: (b: unknown) => ({ ...(b as object), wrapped: true }),
        _decode: (v: unknown) => ({ ...(v as object), decoded: true }),
      }),
    } as unknown as Api);
    const result = (await api.createThing!({ id: "7", body: { name: "a" } })) as unknown;
    const call = providerByUrl("/createThing").writeCall as ProviderCall;
    expect(call.kind).toBe("create");
    expect(call.params).toEqual({ id: "7" });
    expect(call.body).toEqual({ name: "a", wrapped: true });
    expect(result).toEqual({ n: 1, decoded: true });
  });

  it("pUT maps to 'update' and PATCH maps to 'patch'", async () => {
    const api = defineApi({
      updateThing: ep({ url: "/updateThing", method: "PUT" }),
      patchThing: ep({ url: "/patchThing", method: "PATCH" }),
    } as unknown as Api);
    await api.updateThing!({ id: 1, body: {} });
    await api.patchThing!({ id: 2, body: {} });
    expect((providerByUrl("/updateThing").writeCall as ProviderCall).kind).toBe("update");
    expect((providerByUrl("/patchThing").writeCall as ProviderCall).kind).toBe("patch");
  });

  it("dELETE maps to write kind 'remove' with params only", async () => {
    const api = defineApi({
      removeThing: ep({
        url: "/removeThing",
        method: "DELETE",
        _transform: { id: (v: unknown) => Number(v) },
      }),
    } as unknown as Api);
    const result = (await api.removeThing!({ id: "9" })) as unknown;
    const call = providerByUrl("/removeThing").writeCall as ProviderCall;
    expect(call.kind).toBe("remove");
    expect(call.params).toEqual({ id: 9 });
    expect(call.body).toBeUndefined();
    expect(result).toEqual(RAW);
  });

  it("pOST without body args still issues a write with undefined body", async () => {
    const api = defineApi({ noBody: ep({ url: "/noBody", method: "POST" }) } as unknown as Api);
    await api.noBody!({ token: "t" });
    const call = providerByUrl("/noBody").writeCall as ProviderCall;
    expect(call.kind).toBe("create");
    expect(call.params).toEqual({ token: "t" });
    expect(call.body).toBeUndefined();
  });
});
