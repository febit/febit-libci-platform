/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { describe, expect, it } from "vitest";

import { mergeOffsetPage } from "./merge";

interface Row {
  id: string | number;
}

function rowsOf<T extends Row>(rows: T[]): (string | number)[] {
  return rows.map(r => r.id);
}

describe("mergeOffsetPage", () => {
  it("page 1 replaces existing rows", () => {
    const merged = mergeOffsetPage<Row>([{ id: 1 }], [{ id: 2 }], 1, 20);
    expect(rowsOf(merged)).toEqual([2]);
  });

  it("appends pages in order", () => {
    const merged = mergeOffsetPage<Row>([{ id: 1 }], [{ id: 2 }, { id: 3 }], 2, 20);
    expect(rowsOf(merged)).toEqual([1, 2, 3]);
  });

  it("keeps cross-page duplicates once", () => {
    const merged = mergeOffsetPage<Row>([{ id: 1 }, { id: 2 }], [{ id: 2 }, { id: 3 }], 3, 20);
    expect(rowsOf(merged)).toEqual([1, 2, 3]);
  });

  it("deduplicates string keys (repo id)", () => {
    const merged = mergeOffsetPage<Row>([{ id: "a" }], [{ id: "a" }, { id: "b" }], 2, 20);
    expect(rowsOf(merged)).toEqual(["a", "b"]);
  });

  it("refreshing loaded page 2 replaces content and removes deleted rows", () => {
    const prev = [{ id: 1 }, { id: 2 }, { id: 3 }, { id: 4 }];
    const merged = mergeOffsetPage<Row>(prev, [{ id: 3 }], 2, 2);
    expect(rowsOf(merged)).toEqual([1, 2, 3]);
  });

  it("refresh inserts new rows at page position, no duplicate", () => {
    const prev = [{ id: 1 }, { id: 2 }, { id: 3 }, { id: 4 }];
    const merged = mergeOffsetPage<Row>(prev, [{ id: 5 }, { id: 4 }], 2, 2);
    expect(rowsOf(merged)).toEqual([1, 2, 5, 4]);
  });
});
