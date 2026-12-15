/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { describe, expect, it } from "vitest";
import { createRowKey } from "@/shared/utils/rowKey";

describe("shared/utils/rowKey", () => {
  it("same object reference returns same id", () => {
    const key = createRowKey<{ v: number }>();
    const a = { v: 1 };
    expect(key(a)).toBe(key(a));
  });

  it("different references get different ids", () => {
    const key = createRowKey<{ v: number }>();
    const a = { v: 1 };
    const b = { v: 1 };
    expect(key(a)).not.toBe(key(b));
  });

  it("ids increase from 0", () => {
    const key = createRowKey<{ v: number }>();
    const ids = [key({ v: 1 }), key({ v: 2 }), key({ v: 3 })];
    expect(ids).toEqual([0, 1, 2]);
  });

  it("assigned ids stay stable", () => {
    const key = createRowKey<{ v: number }>();
    const a = { v: 1 };
    const first = key(a);
    // 同一引用再次取 key 必须返回同一 id；append 去重与 Vue 列表 patch 都依赖此稳定性。
    expect(key(a)).toBe(first);
  });
});
