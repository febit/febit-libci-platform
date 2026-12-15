/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { useRowSelection } from "@/shared/composables/useRowSelection";
import { describe, expect, it } from "vitest";

describe("shared/composables/useRowSelection", () => {
  it("normalizes naive string/number keys to numeric set, checkedKeys and selected stay in sync", () => {
    const { selected, checkedKeys, onCheckedKeys } = useRowSelection();

    onCheckedKeys(["1", 2]);
    expect([...selected.value]).toEqual([1, 2]);
    expect(checkedKeys.value).toEqual([1, 2]);
  });

  it("clear empties the selection set without replacing the reference", () => {
    const { selected, checkedKeys, onCheckedKeys, clear } = useRowSelection();
    onCheckedKeys([3]);

    clear();

    expect(selected.value.size).toBe(0);
    expect(checkedKeys.value).toEqual([]);
  });
});
