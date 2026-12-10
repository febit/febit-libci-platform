/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
/** JobSpec fields are arbitrary JSON: use these instead of casting, or `[object Object]` leaks into the UI. */

export function asText(v: unknown): string {
  if (v == null) {
    return "—";
  }
  if (typeof v === "string") {
    return v;
  }
  return String(v);
}

export function asList(v: unknown): string[] {
  return Array.isArray(v) ? (v as unknown[]).map(asText) : [];
}

export function asRecord(v: unknown): Record<string, unknown> | undefined {
  return v && typeof v === "object" && !Array.isArray(v) ? (v as Record<string, unknown>) : undefined;
}

export function varValueText(v: unknown): string {
  if (v !== null && typeof v === "object") {
    return JSON.stringify(v);
  }
  return asText(v);
}
