/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { describe, expect, it } from "vitest";

import { numericId } from "./numericId";

describe("numericId", () => {
  it("keeps positive safe integers", () => {
    expect(numericId(1)).toBe(1);
    expect(numericId(42)).toBe(42);
    expect(numericId(Number.MAX_SAFE_INTEGER)).toBe(Number.MAX_SAFE_INTEGER);
  });

  it("accepts numeric strings from routes, query strings and form inputs", () => {
    expect(numericId("1")).toBe(1);
    expect(numericId("12345")).toBe(12345);
    expect(numericId(" 7 ")).toBe(7);
  });

  it.each([
    ["NaN literal", Number.NaN],
    ["NaN via arithmetic", 0 / 0],
    ["empty string", ""],
    ["blank string", "   "],
    ["zero", 0],
    ["string zero", "0"],
    ["negative integer", -1],
    ["negative numeric string", "-12"],
    ["fraction", 1.5],
    ["unsafe integer", Number.MAX_SAFE_INTEGER + 1],
    ["unsafe integer string", "9007199254740992"],
    ["Infinity", Number.POSITIVE_INFINITY],
    ["-Infinity", Number.NEGATIVE_INFINITY],
    ["non-numeric string", "abc"],
    ["partially numeric string", "12abc"],
    ["null", null],
    ["undefined", undefined],
  ])("maps %s to 0", (_label, value) => {
    expect(numericId(value)).toBe(0);
  });

  it("follows Number() coercion for values beyond the listed cases", () => {
    expect(numericId(true)).toBe(1);
    expect(numericId("1e3")).toBe(1000);
    expect(numericId([])).toBe(0);
  });
});
