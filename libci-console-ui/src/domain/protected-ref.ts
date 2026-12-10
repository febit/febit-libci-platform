/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { ProtectedRef } from "@/api/schema";

export const DEFAULT_MATCH_TYPE = "EXACT" as const;

export type ProtectedRefPatternProblem = "edge-space";

/**
 * The only client-side rule: a pattern is stored verbatim, so an edge space silently never matches.
 *
 * <p>Matching is not implemented here: the backend applies Spring's {@code AntPathMatcher}, whose segment-scoped
 * {@code *}, cross-segment {@code **}, {@code {name}} / {@code {name:regex}} templates and trailing-separator rules are
 * path semantics that a hand-written port will drift from. The preview endpoint answers it instead.
 */
export function protectedRefPatternProblem(rule: ProtectedRef): ProtectedRefPatternProblem | null {
  const pattern = rule.pattern ?? "";
  if (pattern.trim() === "") {
    return null;
  }
  return pattern === pattern.trim() ? null : "edge-space";
}
