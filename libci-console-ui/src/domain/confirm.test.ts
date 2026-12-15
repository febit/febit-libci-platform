/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { describe, expect, it } from "vitest";

import { isStrictConfirmMatched } from "@/domain/confirm";

describe("domain/confirm.isStrictConfirmMatched", () => {
  it("matches exact input after trim", () => {
    expect(isStrictConfirmMatched("space/proj", "space/proj")).toBe(true);
  });

  it("ignores surrounding spaces", () => {
    expect(isStrictConfirmMatched("  space/proj  ", "space/proj")).toBe(true);
  });

  it("case mismatch fails", () => {
    expect(isStrictConfirmMatched("Space/Proj", "space/proj")).toBe(false);
  });

  it("partial match fails", () => {
    expect(isStrictConfirmMatched("space", "space/proj")).toBe(false);
    expect(isStrictConfirmMatched("proj", "space/proj")).toBe(false);
  });

  it("empty input fails against non-empty target", () => {
    expect(isStrictConfirmMatched("   ", "space/proj")).toBe(false);
  });

  it("both empty matches", () => {
    expect(isStrictConfirmMatched("", "")).toBe(true);
  });
});
