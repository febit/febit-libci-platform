/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { describe, expect, it } from "vitest";

import { DELETE, GET, LIST, PATCH, POST, PUT, SEARCH, typeOf } from "@/shared/http/dsl/factories";

describe("dsl factories", () => {
  it("gET builds a non-paged, non-source GET endpoint", () => {
    const ep = GET({ url: "/jobs", returns: typeOf<unknown>() });
    expect(ep.method).toBe("GET");
    expect(ep.url).toBe("/jobs");
    expect(ep.source).toBe(false);
    expect(ep.paged).toBe(false);
    expect(ep._body).toBeUndefined();
  });

  it("pOST captures body / returns as decode hooks", () => {
    const body = (v: unknown) => v;
    const returns = (v: unknown) => v;
    const ep = POST({ url: "/jobs", body, returns });
    expect(ep.method).toBe("POST");
    expect(ep.source).toBe(false);
    expect(ep._body).toBe(body);
    expect(ep._decode).toBe(returns);
  });

  it("pUT and PATCH map to their HTTP methods", () => {
    expect(PUT({ url: "/x", body: typeOf<unknown>(), returns: typeOf<unknown>() }).method).toBe("PUT");
    expect(PATCH({ url: "/x", body: typeOf<unknown>(), returns: typeOf<unknown>() }).method).toBe("PATCH");
  });

  it("dELETE builds a remove endpoint", () => {
    const ep = DELETE({ url: "/x", returns: typeOf<unknown>() });
    expect(ep.method).toBe("DELETE");
    expect(ep.source).toBe(false);
  });

  it("sEARCH is a paged source POST", () => {
    const ep = SEARCH({ url: "/search", body: typeOf<unknown>(), returns: typeOf<unknown>() });
    expect(ep.method).toBe("POST");
    expect(ep.source).toBe(true);
    expect(ep.paged).toBe(true);
  });

  it("lIST is a source POST without paging", () => {
    const ep = LIST({ url: "/list", body: typeOf<unknown>(), returns: typeOf<unknown>() });
    expect(ep.method).toBe("POST");
    expect(ep.source).toBe(true);
    expect(ep.paged).toBe(false);
  });

  it("typeOf returns an empty carrier used only for inference", () => {
    expect(typeOf<string>()).toEqual({});
  });
});
