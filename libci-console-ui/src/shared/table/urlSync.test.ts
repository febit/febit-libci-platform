/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { describe, expect, it } from "vitest";
import {
  mergeQueryPatch,
  queryEnumList,
  queryEnumValue,
  queryString,
  readNavQuery,
  readSortQuery,
  sameQuery,
  writeNavQuery,
  writeSortQuery,
} from "./urlSync";

describe("table/urlSync", () => {
  it("reads query scalars, lists and enums", () => {
    const query = { q: "abc", types: "A,B,,C", bad: ["", "x"] } as const;
    expect(queryString(query.q)).toBe("abc");
    expect(queryString(query.bad)).toBeUndefined();
    expect(queryEnumList(query.types, { A: 1, C: 1 } as const)).toEqual(["A", "C"]);
    expect(queryEnumList("X,Y", { A: 1 } as const)).toBeUndefined();
    expect(queryEnumValue("toString", { A: 1 } as const)).toBeUndefined();
    expect(queryEnumList("toString,A", { A: 1 } as const)).toEqual(["A"]);
  });

  it("sort and pagination round-trip", () => {
    expect(readSortQuery({ sort: "createdAt:desc" })).toEqual({ key: "createdAt", order: "desc" });
    expect(readSortQuery({ sort: "createdAt:sideways" })).toBeUndefined();
    expect(writeSortQuery({ columnKey: "createdAt", order: "descend" })).toEqual({ sort: "createdAt:desc" });
    expect(writeSortQuery({ columnKey: undefined, order: undefined })).toEqual({ sort: undefined });

    expect(readNavQuery({ page: "3", size: "50" })).toEqual({ page: 3, size: 50 });
    expect(readNavQuery({ page: "0", size: "50" })).toBeUndefined();
    expect(writeNavQuery({ page: 3, size: 50 })).toEqual({ page: "3", size: "50" });
  });

  it("patch overwrites declared keys and deletes undefined", () => {
    const next = mergeQueryPatch({ tab: "overview", q: "old" }, { q: undefined, sort: "id:asc" });
    expect(next).toEqual({ tab: "overview", sort: "id:asc" });
    expect(sameQuery({ tab: "overview", sort: "id:asc" }, next)).toBe(true);
    expect(sameQuery({ tab: "settings" }, next)).toBe(false);
  });
});
