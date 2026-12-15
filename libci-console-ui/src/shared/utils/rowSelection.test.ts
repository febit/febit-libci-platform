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
  it("keeps previous selections, adds new ones", () => {
    const pageOne = [row(1, "a"), row(2, "b")];
    const pageTwo = [row(3, "c"), row(4, "d")];

    const selected = mergeRowSelection(new Map(), [1, 2], pageOne, r => r.id);
    const merged = mergeRowSelection(selected, [1, 2, 3], pageTwo, r => r.id);

    expect([...merged.keys()]).toEqual([1, 2, 3]);
    expect(merged.get(1)?.code).toBe("a");
    expect(merged.get(3)?.code).toBe("c");
  });

  it("removes unselected rows across pages", () => {
    const pageTwo = [row(3, "c")];
    const selected = new Map([
      [1, row(1, "a")],
      [2, row(2, "b")],
    ]);

    const merged = mergeRowSelection(selected, [1], pageTwo, r => r.id);
    expect([...merged.keys()]).toEqual([1]);
  });

  it("skips rows without a key", () => {
    const page = [{ id: undefined, code: "x" } as unknown as Row, row(2, "b")];
    const merged = mergeRowSelection(new Map(), [2], page, r => r.id);
    expect([...merged.keys()]).toEqual([2]);
  });

  it("string and number keys match", () => {
    const merged = mergeRowSelection(new Map([[1, row(1, "a")]]), ["1"], [], r => r.id);
    expect(merged.size).toBe(1);
  });
});
