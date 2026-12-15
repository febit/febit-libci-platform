/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { describe, expect, it } from "vitest";
import { PERMISSION_CATALOG } from "./permissionCatalog";

describe("pERMISSION_CATALOG", () => {
  it("non-empty array of valid permission code strings", () => {
    expect(Array.isArray(PERMISSION_CATALOG)).toBe(true);
    expect(PERMISSION_CATALOG.length).toBeGreaterThan(0);
    for (const code of PERMISSION_CATALOG) {
      expect(typeof code).toBe("string");
      expect(code).toMatch(/^(perm:libci:|project:this:)/);
    }
  });

  it("no duplicate codes (prevents duplicate leaves in tree)", () => {
    expect(new Set(PERMISSION_CATALOG).size).toBe(PERMISSION_CATALOG.length);
  });
});
