/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { TracePage } from "@/api/schema";
import { describe, expect, it } from "vitest";
import { isTracePage, toSlice } from "./trace-page";

const line = (text: string) => ({ text });

function page(over: Partial<TracePage> = {}): TracePage {
  return {
    lines: [line("a\n"), line("b\n")],
    startLine: 1,
    nextAfter: 3,
    totalLines: 2,
    truncated: false,
    lastLineComplete: true,
    finished: false,
    ...over,
  };
}

describe("toSlice", () => {
  it("dto 字段映射为领域字段", () => {
    expect(toSlice(page({ startLine: 5, nextAfter: 3, nextBefore: 4, totalLines: 20 }))).toEqual({
      lines: page().lines,
      anchor: 5,
      total: 20,
      finished: false,
      before: 4,
      lastLineComplete: true,
    });
  });

  it("nextBefore=null（到顶）→ before=null", () => {
    const slice = toSlice(page({ lines: [], startLine: 1, nextAfter: 1, totalLines: 0, finished: true }));
    expect(slice.before).toBeNull();
    expect(slice.finished).toBe(true);
  });
});

describe("isTracePage", () => {
  it("只接受带 lines 数组的对象", () => {
    expect(isTracePage(page())).toBe(true);
    expect(isTracePage({})).toBe(false);
    expect(isTracePage(null)).toBe(false);
    expect(isTracePage([])).toBe(false);
  });
});
