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
  it("page 1 视为新查询，替换已有行", () => {
    const merged = mergeOffsetPage<Row>([{ id: 1 }], [{ id: 2 }], 1, 20);
    expect(rowsOf(merged)).toEqual([2]);
  });

  it("翻页按顺序追加", () => {
    const merged = mergeOffsetPage<Row>([{ id: 1 }], [{ id: 2 }, { id: 3 }], 2, 20);
    expect(rowsOf(merged)).toEqual([1, 2, 3]);
  });

  it("跨页重复的行只保留一次", () => {
    const merged = mergeOffsetPage<Row>([{ id: 1 }, { id: 2 }], [{ id: 2 }, { id: 3 }], 3, 20);
    expect(rowsOf(merged)).toEqual([1, 2, 3]);
  });

  it("字符串主键（仓库 id）同样去重", () => {
    const merged = mergeOffsetPage<Row>([{ id: "a" }], [{ id: "a" }, { id: "b" }], 2, 20);
    expect(rowsOf(merged)).toEqual(["a", "b"]);
  });

  it("刷新已加载的第 2 页：替换该页内容并移除已删除行", () => {
    const prev = [{ id: 1 }, { id: 2 }, { id: 3 }, { id: 4 }];
    const merged = mergeOffsetPage<Row>(prev, [{ id: 3 }], 2, 2);
    expect(rowsOf(merged)).toEqual([1, 2, 3]);
  });

  it("刷新第 2 页时新增行插在该页位置，不重复", () => {
    const prev = [{ id: 1 }, { id: 2 }, { id: 3 }, { id: 4 }];
    const merged = mergeOffsetPage<Row>(prev, [{ id: 5 }, { id: 4 }], 2, 2);
    expect(rowsOf(merged)).toEqual([1, 2, 5, 4]);
  });
});
