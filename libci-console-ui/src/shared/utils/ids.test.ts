/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { isCommitId, toIdList } from "@/shared/utils/ids";
import { describe, expect, it } from "vitest";

describe("shared/utils/ids", () => {
  it("commit id accepts 40/64 hex only, short sha rejected", () => {
    expect(isCommitId("a".repeat(40))).toBe(true);
    expect(isCommitId("A".repeat(64))).toBe(true);
    expect(isCommitId("abc1234")).toBe(false);
    expect(isCommitId("a".repeat(39))).toBe(false);
    expect(isCommitId("g".repeat(40))).toBe(false);
  });

  it("toIdList normalizes empty, wraps scalar, keeps array ref", () => {
    const ids = [1, 2];
    expect(toIdList(null)).toEqual([]);
    expect(toIdList(undefined)).toEqual([]);
    expect(toIdList(7)).toEqual([7]);
    expect(toIdList(ids)).toBe(ids);
  });
});
