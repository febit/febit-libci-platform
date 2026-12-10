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
  it("未填写的行不算问题（可能是还没填）", () => {
    expect(protectedRefPatternProblem(rule(""))).toBeNull();
    expect(protectedRefPatternProblem(rule("   "))).toBeNull();
  });

  it("普通 pattern 不报问题", () => {
    expect(protectedRefPatternProblem(rule("refs/heads/main"))).toBeNull();
    expect(protectedRefPatternProblem(rule("refs/heads/**", "ANT"))).toBeNull();
    expect(protectedRefPatternProblem(rule("v\\d+", "REGEX"))).toBeNull();
  });

  it("前后空白报 edge-space：后端原样存储，这类规则永远匹配不到", () => {
    expect(protectedRefPatternProblem(rule(" refs/heads/main"))).toBe("edge-space");
    expect(protectedRefPatternProblem(rule("refs/heads/main "))).toBe("edge-space");
    expect(protectedRefPatternProblem(rule("\trefs/heads/main", "PREFIX"))).toBe("edge-space");
  });

  it("不动正则有效性：方言差异（Java vs JS）由后端判定", () => {
    expect(protectedRefPatternProblem(rule("v(\\d+", "REGEX"))).toBeNull();
  });
});
