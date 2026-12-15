/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { describe, expect, it } from "vitest";
import { isActionFailure } from "./actionResult";

describe("isActionFailure (failure detection)", () => {
  it("legacy `false` counts as failure", () => {
    expect(isActionFailure(false)).toBe(true);
  });

  it("mutation ok:false counts as failure", () => {
    expect(isActionFailure({ ok: false, error: { code: "X" } })).toBe(true);
  });

  it("success and no return value pass", () => {
    expect(isActionFailure({ ok: true, data: 1 })).toBe(false);
    expect(isActionFailure(undefined)).toBe(false);
    expect(isActionFailure(null)).toBe(false);
    expect(isActionFailure(true)).toBe(false);
    expect(isActionFailure({ something: "else" })).toBe(false);
  });
});
