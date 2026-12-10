/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { describe, expect, it } from "vitest";
import { isActionFailure } from "./actionResult";

describe("isActionFailure（动作失败判定）", () => {
  it("legacy `false` 视为失败", () => {
    expect(isActionFailure(false)).toBe(true);
  });

  it("mutation 结果的 ok:false 视为失败", () => {
    expect(isActionFailure({ ok: false, error: { code: "X" } })).toBe(true);
  });

  it("成功与无返回值都不算失败", () => {
    expect(isActionFailure({ ok: true, data: 1 })).toBe(false);
    expect(isActionFailure(undefined)).toBe(false);
    expect(isActionFailure(null)).toBe(false);
    expect(isActionFailure(true)).toBe(false);
    expect(isActionFailure({ something: "else" })).toBe(false);
  });
});
