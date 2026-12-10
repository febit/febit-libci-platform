/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { describe, expect, it } from "vitest";
import { asList, asRecord, asText, varValueText } from "@/domain/job-spec";

describe("domain/job-spec 安全降级", () => {
  describe("asText", () => {
    it("null / undefined → 占位符 —（避免空串歧义）", () => {
      expect(asText(null)).toBe("—");
      expect(asText(undefined)).toBe("—");
    });

    it("字符串原样返回", () => {
      expect(asText("hello")).toBe("hello");
      expect(asText("")).toBe("");
    });

    it("原始类型安全转字符串（0 / false 不被当成空）", () => {
      expect(asText(0)).toBe("0");
      expect(asText(false)).toBe("false");
      expect(asText(42)).toBe("42");
    });

    it("对象退化为 [object Object]（这是已知风险，调用方应先用 rec/varValueText）", () => {
      expect(asText({ a: 1 })).toBe("[object Object]");
      expect(asText([1, 2])).toBe("1,2");
    });
  });

  describe("asList", () => {
    it("数组逐项 asText 展开", () => {
      expect(asList([1, "a", null])).toEqual(["1", "a", "—"]);
    });

    it("非数组 → 空数组（不抛错）", () => {
      expect(asList("x")).toEqual([]);
      expect(asList(null)).toEqual([]);
      expect(asList({})).toEqual([]);
    });

    it("对象元素被 asText 降级为 [object Object]", () => {
      expect(asList([{}])).toEqual(["[object Object]"]);
    });
  });

  describe("rec", () => {
    it("纯对象 → 原样返回", () => {
      const o = { a: 1 };
      expect(asRecord(o)).toBe(o);
    });

    it("数组 / null / 原始类型 → undefined", () => {
      expect(asRecord([])).toBeUndefined();
      expect(asRecord(null)).toBeUndefined();
      expect(asRecord("x")).toBeUndefined();
      expect(asRecord(0)).toBeUndefined();
      expect(asRecord(undefined)).toBeUndefined();
    });
  });

  describe("varValueText", () => {
    it("对象（含数组）走 JSON.stringify，避免 [object Object]", () => {
      expect(varValueText({ a: 1 })).toBe('{"a":1}');
      expect(varValueText([1, 2])).toBe("[1,2]");
    });

    it("null / 原始类型走 asText", () => {
      expect(varValueText(null)).toBe("—");
      expect(varValueText("x")).toBe("x");
      expect(varValueText(5)).toBe("5");
      expect(varValueText(false)).toBe("false");
    });
  });
});
