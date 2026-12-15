/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { describe, expect, it } from "vitest";
import { isDefaultValue } from "@/shared/utils/filter";

describe("isDefaultValue (equals default)", () => {
  it("scalar equal to baseline is default", () => {
    expect(isDefaultValue(0, 0)).toBe(true);
    expect(isDefaultValue("", "")).toBe(true);
    expect(isDefaultValue(false, false)).toBe(true);
    expect(isDefaultValue(null, null)).toBe(true);
    expect(isDefaultValue(undefined, undefined)).toBe(true);
    expect(isDefaultValue("x", "x")).toBe(true);
    expect(isDefaultValue(1, 1)).toBe(true);
  });

  it("scalar different from baseline is not default", () => {
    expect(isDefaultValue(0, undefined)).toBe(false);
    expect(isDefaultValue("", undefined)).toBe(false);
    expect(isDefaultValue("x", "y")).toBe(false);
    expect(isDefaultValue(1, 2)).toBe(false);
    expect(isDefaultValue(true, false)).toBe(false);
  });

  it("object.is semantics: +0 differs from -0", () => {
    expect(isDefaultValue(-0, 0)).toBe(false);
    expect(isDefaultValue(0, -0)).toBe(false);
    expect(isDefaultValue(-0, -0)).toBe(true);
  });

  it("array compares length and items with Object.is", () => {
    expect(isDefaultValue([1, 2], [1, 2])).toBe(true);
    expect(isDefaultValue([1, 2], [2, 1])).toBe(false);
    expect(isDefaultValue([1], [1, 2])).toBe(false);
    expect(isDefaultValue([1, 2], [1, 2, 3])).toBe(false);
  });

  it("array vs non-array baseline uses Object.is", () => {
    expect(isDefaultValue([1], undefined)).toBe(false);
    expect(isDefaultValue([1], [1] as unknown)).toBe(true);
  });
});
