/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { describe, expect, it } from "vitest";
import { mergeRowSelection } from "./rowSelection";

interface Row {
  id: number;
  code: string;
}

const row = (id: number, code: string): Row => ({ id, code });

describe("mergeRowSelection", () => {
  it("保留上一页已选行，并补入当前页新选行", () => {
    const pageOne = [row(1, "a"), row(2, "b")];
    const pageTwo = [row(3, "c"), row(4, "d")];

    const selected = mergeRowSelection(new Map(), [1, 2], pageOne, r => r.id);
    const merged = mergeRowSelection(selected, [1, 2, 3], pageTwo, r => r.id);

    expect([...merged.keys()]).toEqual([1, 2, 3]);
    expect(merged.get(1)?.code).toBe("a");
    expect(merged.get(3)?.code).toBe("c");
  });

  it("取消勾选后从结果中移除（跨页仍能感知）", () => {
    const pageTwo = [row(3, "c")];
    const selected = new Map([
      [1, row(1, "a")],
      [2, row(2, "b")],
    ]);

    const merged = mergeRowSelection(selected, [1], pageTwo, r => r.id);
    expect([...merged.keys()]).toEqual([1]);
  });

  it("key 缺失的行不会被选中", () => {
    const page = [{ id: undefined, code: "x" } as unknown as Row, row(2, "b")];
    const merged = mergeRowSelection(new Map(), [2], page, r => r.id);
    expect([...merged.keys()]).toEqual([2]);
  });

  it("字符串与数字形式的同一 key 视为同一行", () => {
    const merged = mergeRowSelection(new Map([[1, row(1, "a")]]), ["1"], [], r => r.id);
    expect(merged.size).toBe(1);
  });
});
