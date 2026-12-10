/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { describe, expect, it } from "vitest";

import { isStrictConfirmMatched } from "@/domain/confirm";

describe("domain/confirm.isStrictConfirmMatched", () => {
  it("输入与目标完全一致（trim 后）通过", () => {
    expect(isStrictConfirmMatched("space/proj", "space/proj")).toBe(true);
  });

  it("首尾空格被忽略后仍匹配", () => {
    expect(isStrictConfirmMatched("  space/proj  ", "space/proj")).toBe(true);
  });

  it("大小写不同不通过", () => {
    expect(isStrictConfirmMatched("Space/Proj", "space/proj")).toBe(false);
  });

  it("部分匹配（前缀/后缀）不通过", () => {
    expect(isStrictConfirmMatched("space", "space/proj")).toBe(false);
    expect(isStrictConfirmMatched("proj", "space/proj")).toBe(false);
  });

  it("空输入不匹配非空目标", () => {
    expect(isStrictConfirmMatched("   ", "space/proj")).toBe(false);
  });

  it("两者皆空时通过", () => {
    expect(isStrictConfirmMatched("", "")).toBe(true);
  });
});
