/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { describe, expect, it } from "vitest";

import { resolveInAppPath } from "@/shared/utils/navigation";

describe("shared/utils/navigation resolveInAppPath", () => {
  it("站内路径原样返回（含查询串与 hash）", () => {
    expect(resolveInAppPath("/projects/1?tab=ci")).toBe("/projects/1?tab=ci");
    expect(resolveInAppPath("/projects/1#jobs")).toBe("/projects/1#jobs");
  });

  it("协议相对与绝对 URL 一律拒绝（防开放重定向）", () => {
    expect(resolveInAppPath("//evil.example.com/x")).toBeNull();
    expect(resolveInAppPath("/\\evil.example.com")).toBeNull();
    expect(resolveInAppPath("/\\\\evil.example.com")).toBeNull();
    expect(resolveInAppPath("https://evil.example.com")).toBeNull();
    expect(resolveInAppPath("projects/1")).toBeNull();
  });

  it("登录页自身不作为回跳目标（防自指环）", () => {
    expect(resolveInAppPath("/-/sign-in")).toBeNull();
    expect(resolveInAppPath("/-/sign-in?redirect=/x")).toBeNull();
    expect(resolveInAppPath("/-/sign-in#top")).toBeNull();
  });

  it("非字符串输入被拒绝", () => {
    expect(resolveInAppPath(undefined)).toBeNull();
    expect(resolveInAppPath(null)).toBeNull();
    expect(resolveInAppPath(["/x"])).toBeNull();
    expect(resolveInAppPath(42)).toBeNull();
  });
});
