/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { TracePage } from "@/api/schema";
import type { Slice } from "@/shared/trace/buffer";

export function isTracePage(data: unknown): data is TracePage {
  if (typeof data !== "object" || data === null || Array.isArray(data)) {
    return false;
  }
  return Array.isArray((data as TracePage).lines);
}

export function toSlice(page: TracePage): Slice {
  return {
    lines: page.lines ?? [],
    anchor: page.startLine ?? 1,
    total: page.totalLines ?? 0,
    finished: page.finished ?? false,
    before: page.nextBefore ?? null,
    lastLineComplete: page.lastLineComplete ?? true,
  };
}
