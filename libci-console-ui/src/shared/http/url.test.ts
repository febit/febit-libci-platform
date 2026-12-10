/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { describe, expect, it } from "vitest";
import { expandUrl } from "@/shared/http/url";

describe("expandUrl（路径模板 + 查询参数展开）", () => {
  it("无参数 → 原样路径 + 空 query", () => {
    expect(expandUrl("/api/x")).toEqual({ path: "/api/x", query: {} });
  });

  it("{k} 占位被编码替换，不再进入 query", () => {
    expect(expandUrl("/api/{id}", { id: 5 })).toEqual({ path: "/api/5", query: {} });
    expect(expandUrl("/api/{id}", { id: "a b" })).toEqual({ path: "/api/a%20b", query: {} });
  });

  it("{*k} 保留路径分隔符，仅逐段编码", () => {
    expect(expandUrl("/api/{*slug}", { slug: "a/b" })).toEqual({ path: "/api/a/b", query: {} });
    expect(expandUrl("/api/{*slug}", { slug: "a b/c" })).toEqual({ path: "/api/a%20b/c", query: {} });
  });

  it("未匹配的参数沉淀到 query", () => {
    expect(expandUrl("/api/x", { a: 1, b: 2 })).toEqual({ path: "/api/x", query: { a: 1, b: 2 } });
  });

  it("undefined 参数被跳过（不进入 query）", () => {
    expect(expandUrl("/api/x", { a: 1, b: undefined })).toEqual({ path: "/api/x", query: { a: 1 } });
  });

  it("混合：占位替换 + 剩余入 query", () => {
    expect(expandUrl("/api/{id}", { id: 9, q: "x" })).toEqual({ path: "/api/9", query: { q: "x" } });
  });
});
