/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { describe, expect, it } from "vitest";
import { isDefaultValue } from "@/shared/utils/filter";

describe("isDefaultValue（值是否等于默认基准）", () => {
  it("标量：与基准相等（Object.is）视为默认", () => {
    expect(isDefaultValue(0, 0)).toBe(true);
    expect(isDefaultValue("", "")).toBe(true);
    expect(isDefaultValue(false, false)).toBe(true);
    expect(isDefaultValue(null, null)).toBe(true);
    expect(isDefaultValue(undefined, undefined)).toBe(true);
    expect(isDefaultValue("x", "x")).toBe(true);
    expect(isDefaultValue(1, 1)).toBe(true);
  });

  it("标量：与基准不等视为非默认", () => {
    expect(isDefaultValue(0, undefined)).toBe(false);
    expect(isDefaultValue("", undefined)).toBe(false);
    expect(isDefaultValue("x", "y")).toBe(false);
    expect(isDefaultValue(1, 2)).toBe(false);
    expect(isDefaultValue(true, false)).toBe(false);
  });

  it("object.is 语义：+0 与 -0 视为不同", () => {
    expect(isDefaultValue(-0, 0)).toBe(false);
    expect(isDefaultValue(0, -0)).toBe(false);
    expect(isDefaultValue(-0, -0)).toBe(true);
  });

  it("数组：长度与元素逐项 Object.is 比较", () => {
    expect(isDefaultValue([1, 2], [1, 2])).toBe(true);
    expect(isDefaultValue([1, 2], [2, 1])).toBe(false);
    expect(isDefaultValue([1], [1, 2])).toBe(false);
    expect(isDefaultValue([1, 2], [1, 2, 3])).toBe(false);
  });

  it("数组 vs 非数组基准：直接 Object.is，视为非默认", () => {
    expect(isDefaultValue([1], undefined)).toBe(false);
    expect(isDefaultValue([1], [1] as unknown)).toBe(true);
  });
});
