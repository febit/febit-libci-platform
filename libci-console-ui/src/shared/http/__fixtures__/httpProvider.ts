/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { vi } from "vitest";

// Reusable test base for `@/shared/http/dsl` api modules. It mocks `@/shared/http/provider` at module
// load and captures every read/write call, so an api test can assert on the wire query
// (params/body/page) — including `_transform`-applied defaults — without a real network.
//
// Usage (import this BEFORE the api module under test, so the mock is registered first):
//
//   import { providerHarness } from "@/shared/http/__fixtures__/httpProvider";
//   import { SomeApi } from "@/api/some-api";
//
// then call `providerHarness.readCallOf(url)` / `providerHarness.writeCallOf(url, method)` to inspect
// the captured query. Matching is by `{ url, method }` because two endpoints (e.g. PUT update vs
// DELETE remove) can share the same url.

export interface CapturedRead {
  params?: Record<string, unknown>;
  page?: unknown;
  body?: unknown;
  headers?: unknown;
}

export interface CapturedWrite {
  kind: string;
  params?: Record<string, unknown>;
  body?: unknown;
  headers?: unknown;
}

export interface FakeProvider {
  spec: { url: string; method: string };
  readCall?: CapturedRead;
  writeCall?: CapturedWrite;
  read: (q: CapturedRead) => unknown;
  write: (op: CapturedWrite) => unknown;
}

export interface ProviderHarness {
  providers: FakeProvider[];
  providerByUrl: (url: string, method?: string) => FakeProvider;
  readCallOf: (url: string, method?: string) => CapturedRead;
  writeCallOf: (url: string, method?: string) => CapturedWrite;
}

const harness = vi.hoisted(() => {
  const providers: FakeProvider[] = [];
  const fakeSource = (v: unknown) => ({
    map: (fn: (d: unknown) => unknown) => fakeSource(fn(v)),
    toPromise: () => Promise.resolve(v),
  });
  const makeProvider = (spec: unknown): FakeProvider => {
    const state: { readCall?: CapturedRead; writeCall?: CapturedWrite } = {};
    const p: FakeProvider = {
      spec: spec as { url: string; method: string },
      get readCall() {
        return state.readCall;
      },
      get writeCall() {
        return state.writeCall;
      },
      read(q: CapturedRead) {
        state.readCall = q;
        return fakeSource(undefined);
      },
      write(op: CapturedWrite) {
        state.writeCall = op;
        return fakeSource(undefined);
      },
    };
    providers.push(p);
    return p;
  };
  return { providers, makeProvider };
});

vi.mock("@/shared/http/provider", () => ({
  createHttpProvider: harness.makeProvider,
}));

function createProviderAccessors(providers: FakeProvider[]) {
  const providerByUrl = (url: string, method?: string): FakeProvider => {
    const found = providers.find(p => p.spec.url === url && (method === undefined || p.spec.method === method));
    if (!found) {
      throw new Error(`no provider registered for url=${url}${method ? ` method=${method}` : ""}`);
    }
    return found;
  };
  return {
    providerByUrl,
    readCallOf: (url: string, method?: string): CapturedRead => {
      const call = providerByUrl(url, method).readCall;
      if (!call) {
        throw new Error(`read not captured for url=${url}`);
      }
      return call;
    },
    writeCallOf: (url: string, method?: string): CapturedWrite => {
      const call = providerByUrl(url, method).writeCall;
      if (!call) {
        throw new Error(`write not captured for url=${url}`);
      }
      return call;
    },
  };
}

export const providerHarness: ProviderHarness = {
  providers: harness.providers,
  ...createProviderAccessors(harness.providers),
};
