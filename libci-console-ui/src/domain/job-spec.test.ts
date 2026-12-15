/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { describe, expect, it } from "vitest";
import { asList, asRecord, asText, varValueText } from "@/domain/job-spec";

describe("domain/job-spec safe fallbacks", () => {
  describe("asText", () => {
    it("null / undefined -> placeholder —", () => {
      expect(asText(null)).toBe("—");
      expect(asText(undefined)).toBe("—");
    });

    it("returns strings unchanged", () => {
      expect(asText("hello")).toBe("hello");
      expect(asText("")).toBe("");
    });

    it("primitives convert to strings; 0 / false kept", () => {
      expect(asText(0)).toBe("0");
      expect(asText(false)).toBe("false");
      expect(asText(42)).toBe("42");
    });

    it("objects degrade to [object Object]", () => {
      expect(asText({ a: 1 })).toBe("[object Object]");
      expect(asText([1, 2])).toBe("1,2");
    });
  });

  describe("asList", () => {
    it("expands arrays item by item with asText", () => {
      expect(asList([1, "a", null])).toEqual(["1", "a", "—"]);
    });

    it("non-array -> empty array, no throw", () => {
      expect(asList("x")).toEqual([]);
      expect(asList(null)).toEqual([]);
      expect(asList({})).toEqual([]);
    });

    it("object elements degrade to [object Object]", () => {
      expect(asList([{}])).toEqual(["[object Object]"]);
    });
  });

  describe("rec", () => {
    it("plain object -> returned unchanged", () => {
      const o = { a: 1 };
      expect(asRecord(o)).toBe(o);
    });

    it("array / null / primitive -> undefined", () => {
      expect(asRecord([])).toBeUndefined();
      expect(asRecord(null)).toBeUndefined();
      expect(asRecord("x")).toBeUndefined();
      expect(asRecord(0)).toBeUndefined();
      expect(asRecord(undefined)).toBeUndefined();
    });
  });

  describe("varValueText", () => {
    it("objects and arrays use JSON.stringify", () => {
      expect(varValueText({ a: 1 })).toBe('{"a":1}');
      expect(varValueText([1, 2])).toBe("[1,2]");
    });

    it("null / primitives use asText", () => {
      expect(varValueText(null)).toBe("—");
      expect(varValueText("x")).toBe("x");
      expect(varValueText(5)).toBe("5");
      expect(varValueText(false)).toBe("false");
    });
  });
});
