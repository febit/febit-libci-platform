/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { describe, expect, it } from "vitest";
import { expandUrl } from "@/shared/http/url";

describe("expandUrl (path template + query params)", () => {
  it("no args -> path as-is + empty query", () => {
    expect(expandUrl("/api/x")).toEqual({ path: "/api/x", query: {} });
  });

  it("{k} placeholder encoded and replaced, not in query", () => {
    expect(expandUrl("/api/{id}", { id: 5 })).toEqual({ path: "/api/5", query: {} });
    expect(expandUrl("/api/{id}", { id: "a b" })).toEqual({ path: "/api/a%20b", query: {} });
  });

  it("{*k} keeps path separators, encodes each segment", () => {
    expect(expandUrl("/api/{*slug}", { slug: "a/b" })).toEqual({ path: "/api/a/b", query: {} });
    expect(expandUrl("/api/{*slug}", { slug: "a b/c" })).toEqual({ path: "/api/a%20b/c", query: {} });
  });

  it("unmatched params go to query", () => {
    expect(expandUrl("/api/x", { a: 1, b: 2 })).toEqual({ path: "/api/x", query: { a: 1, b: 2 } });
  });

  it("undefined params skipped (not in query)", () => {
    expect(expandUrl("/api/x", { a: 1, b: undefined })).toEqual({ path: "/api/x", query: { a: 1 } });
  });

  it("mixed: placeholder replacement + rest into query", () => {
    expect(expandUrl("/api/{id}", { id: 9, q: "x" })).toEqual({ path: "/api/9", query: { q: "x" } });
  });
});
