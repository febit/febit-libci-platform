/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { Pageable } from "@/shared/contract";
import { assertNever, brand, pageToQuery, SKIP } from "@/shared/contract";
import { describe, expect, it } from "vitest";

describe("brand / assertNever (nominal type helpers)", () => {
  it("brand returns same reference as input (type-only tag, no runtime cost)", () => {
    const raw = { id: 1, name: "x" };
    const tagged = brand<{ id: number; name: string }, "VO">({ ...raw });
    expect(tagged).toEqual(raw);
    expect(tagged).not.toBe(raw);
  });

  it("assertNever always throws Error including the passed value", () => {
    expect(() => assertNever("unexpected" as never)).toThrowError(/unexpected/);
    expect(() => assertNever(42 as never)).toThrowError(/42/);
  });
});

describe("pageToQuery (pagination -> query params)", () => {
  it("no args -> empty object", () => {
    expect(pageToQuery()).toEqual({});
  });

  it("basic pagination: page + size always output", () => {
    expect(pageToQuery({ page: 1, size: 20 } satisfies Pageable)).toEqual({ page: 1, size: 20 });
  });

  it("outputs order when present", () => {
    expect(pageToQuery({ page: 1, size: 20, order: "desc" } satisfies Pageable)).toEqual({
      page: 1,
      size: 20,
      order: "desc",
    });
  });

  it("sort sent in full (backend accepts multiple columns as repeated params)", () => {
    expect(pageToQuery({ page: 1, size: 20, sort: ["name", "id"], order: "asc" } satisfies Pageable)).toEqual({
      page: 1,
      size: 20,
      sort: ["name", "id"],
      order: "asc",
    });
  });

  it("sort undefined / empty -> no sort output", () => {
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

describe("source base primitive (SKIP)", () => {
  it("treats SKIP as a defined sentinel", () => {
    expect(SKIP).toBeDefined();
    expect(SKIP).toBe(SKIP);
  });
});
