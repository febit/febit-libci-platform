/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { describe, expect, it } from "vitest";

import { resolveInAppPath } from "@/shared/utils/navigation";

describe("shared/utils/navigation resolveInAppPath", () => {
  it("in-app path returned as-is (query and hash)", () => {
    expect(resolveInAppPath("/projects/1?tab=ci")).toBe("/projects/1?tab=ci");
    expect(resolveInAppPath("/projects/1#jobs")).toBe("/projects/1#jobs");
  });

  it("rejects protocol-relative and absolute URLs", () => {
    expect(resolveInAppPath("//evil.example.com/x")).toBeNull();
    expect(resolveInAppPath("/\\evil.example.com")).toBeNull();
    expect(resolveInAppPath("/\\\\evil.example.com")).toBeNull();
    expect(resolveInAppPath("https://evil.example.com")).toBeNull();
    expect(resolveInAppPath("projects/1")).toBeNull();
  });

  it("rejects sign-in page as redirect target", () => {
    expect(resolveInAppPath("/-/sign-in")).toBeNull();
    expect(resolveInAppPath("/-/sign-in?redirect=/x")).toBeNull();
    expect(resolveInAppPath("/-/sign-in#top")).toBeNull();
  });

  it("rejects non-string input", () => {
    expect(resolveInAppPath(undefined)).toBeNull();
    expect(resolveInAppPath(null)).toBeNull();
    expect(resolveInAppPath(["/x"])).toBeNull();
    expect(resolveInAppPath(42)).toBeNull();
  });
});
