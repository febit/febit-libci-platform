/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { describe, expect, it } from "vitest";
import { PERMISSION_CATALOG } from "./permissionCatalog";

describe("pERMISSION_CATALOG", () => {
  it("非空数组，且每一项为合法的权限码字符串", () => {
    expect(Array.isArray(PERMISSION_CATALOG)).toBe(true);
    expect(PERMISSION_CATALOG.length).toBeGreaterThan(0);
    for (const code of PERMISSION_CATALOG) {
      expect(typeof code).toBe("string");
      expect(code).toMatch(/^(perm:libci:|project:this:)/);
    }
  });

  it("无重复权限码（防止树渲染出现重复叶子）", () => {
    expect(new Set(PERMISSION_CATALOG).size).toBe(PERMISSION_CATALOG.length);
  });
});
