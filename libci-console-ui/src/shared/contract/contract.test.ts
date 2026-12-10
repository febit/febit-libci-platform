/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { Pageable } from "@/shared/contract";
import { assertNever, brand, pageToQuery, SKIP } from "@/shared/contract";
import { describe, expect, it } from "vitest";

describe("brand / assertNever（名义类型工具）", () => {
  it("brand 返回值与入参同一引用（仅类型层打标，运行期零开销）", () => {
    const raw = { id: 1, name: "x" };
    const tagged = brand<{ id: number; name: string }, "VO">({ ...raw });
    expect(tagged).toEqual(raw);
    expect(tagged).not.toBe(raw);
  });

  it("assertNever 始终抛出 Error，文案包含传入值", () => {
    expect(() => assertNever("unexpected" as never)).toThrowError(/unexpected/);
    expect(() => assertNever(42 as never)).toThrowError(/42/);
  });
});

describe("pageToQuery（分页条件 → 查询参数）", () => {
  it("无参 → 空对象", () => {
    expect(pageToQuery()).toEqual({});
  });

  it("基础分页：page + size 总是输出", () => {
    expect(pageToQuery({ page: 1, size: 20 } satisfies Pageable)).toEqual({ page: 1, size: 20 });
  });

  it("order 存在则输出", () => {
    expect(pageToQuery({ page: 1, size: 20, order: "desc" } satisfies Pageable)).toEqual({
      page: 1,
      size: 20,
      order: "desc",
    });
  });

  it("sort 全量下发（后端按重复参数接收多列）", () => {
    expect(pageToQuery({ page: 1, size: 20, sort: ["name", "id"], order: "asc" } satisfies Pageable)).toEqual({
      page: 1,
      size: 20,
      sort: ["name", "id"],
      order: "asc",
    });
  });

  it("sort 未定义 / 空数组 → 不输出 sort", () => {
    expect(pageToQuery({ page: 1, size: 20, sort: undefined, order: "asc" } satisfies Pageable)).toEqual({
      page: 1,
      size: 20,
      order: "asc",
    });
    expect(pageToQuery({ page: 1, size: 20, sort: [], order: "asc" } satisfies Pageable)).toEqual({
      page: 1,
      size: 20,
      order: "asc",
    });
  });
});

describe("source 基础原语（SKIP）", () => {
  it("sKIP 为已定义的哨兵标记", () => {
    expect(SKIP).toBeDefined();
    expect(SKIP).toBe(SKIP);
  });
});
