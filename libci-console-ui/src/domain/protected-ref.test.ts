/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { ProtectedRef } from "@/api/schema";
import { describe, expect, it } from "vitest";
import { protectedRefPatternProblem } from "./protected-ref";

function rule(pattern: string, matchType: ProtectedRef["matchType"] = "EXACT"): ProtectedRef {
  return { pattern, matchType };
}

describe("protectedRefPatternProblem", () => {
  it("empty row is fine", () => {
    expect(protectedRefPatternProblem(rule(""))).toBeNull();
    expect(protectedRefPatternProblem(rule("   "))).toBeNull();
  });

  it("normal pattern is fine", () => {
    expect(protectedRefPatternProblem(rule("refs/heads/main"))).toBeNull();
    expect(protectedRefPatternProblem(rule("refs/heads/**", "ANT"))).toBeNull();
    expect(protectedRefPatternProblem(rule("v\\d+", "REGEX"))).toBeNull();
  });

  it("surrounding whitespace reports edge-space", () => {
    expect(protectedRefPatternProblem(rule(" refs/heads/main"))).toBe("edge-space");
    expect(protectedRefPatternProblem(rule("refs/heads/main "))).toBe("edge-space");
    expect(protectedRefPatternProblem(rule("\trefs/heads/main", "PREFIX"))).toBe("edge-space");
  });

  it("skips regex validity checks", () => {
    expect(protectedRefPatternProblem(rule("v(\\d+", "REGEX"))).toBeNull();
  });
});
