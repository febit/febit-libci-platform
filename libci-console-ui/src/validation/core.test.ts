/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { describe, expect, it } from "vitest";
import {
  codeUnitLength,
  deriveSlug,
  isRepoPath,
  isSlug,
  maxCount,
  slugify,
  verifyLength,
  verifyName,
  verifyNamespaceName,
  verifyRepoPath,
  verifySlug,
} from "@/validation/core";

describe("verifySlug 与后端 isSlugOrId 决策一致（小写 ASCII）", () => {
  const vectors: Array<[string, boolean]> = [
    ["a-b", true],
    ["a1-b2", true],
    ["123", true],
    ["-a", false],
    ["a-", false],
    ["a_b", false],
    ["a b", false],
  ];
  it.each(vectors)("verifySlug(%j) 通过=%s", (value, valid) => {
    expect(verifySlug(value) === undefined).toBe(valid);
  });
});

describe("verifyRepoPath 允许 slash 分隔的 slug 段", () => {
  const vectors: Array<[string, boolean]> = [
    ["repo", true],
    ["group/repo", true],
    ["group/sub-group/repo-1", true],
    ["/repo", false],
    ["repo/", false],
    ["group//repo", false],
    ["group/-repo", false],
    ["group/repo-", false],
    ["group/re_po", false],
  ];
  it.each(vectors)("verifyRepoPath(%j) 通过=%s", (value, valid) => {
    expect(verifyRepoPath(value) === undefined).toBe(valid);
    expect(isRepoPath(value)).toBe(valid);
  });
});

describe("maxCount 与后端 @Size(List) 决策一致（限元素个数）", () => {
  const rule = maxCount(2);
  const ctx = { label: "Tags" };
  it("allows up to max elements and skips absent values", () => {
    expect(rule.validate(["a", "b"], ctx)).toBeUndefined();
    expect(rule.validate(undefined, ctx)).toBeUndefined();
  });
  it("limits element count, not individual element lengths", () => {
    expect(rule.validate(["x".repeat(500)], ctx)).toBeUndefined();
    expect(rule.validate(["a", "b", "c"], ctx)).toBeDefined();
  });
});

describe("verifyName 与后端 verifyName 决策一致", () => {
  const vectors: Array<[string | null, boolean]> = [
    [null, true],
    ["", true],
    ["a".repeat(200), false],
    ["a\nb", false],
    ["a\tb", false],
    ["a　b", false],
    ["a  b", false],
    [" a", false],
    ["a ", false],
    ["-a", false],
    ["Hello (World) #1", true],
    ["a.b-c_d", true],
    ["a b c", true],
  ];
  it.each(vectors)("verifyName(%j) 通过=%s", (value, valid) => {
    expect(verifyName(value) === undefined).toBe(valid);
  });
});

describe("verifyNamespaceName 与后端 isNamespaceName 决策一致（非空）", () => {
  const vectors: Array<[string, boolean]> = [
    ["a".repeat(100), false],
    [" a", false],
    ["a ", false],
    ["-", false],
    ["--", false],
    ["a@b", false],
    ["a(b)", false],
    ["a)b", false],
    ["prod", true],
    // oxlint-disable-next-line no-template-curly-in-string -- namespace names allow ${}
    ["a-b_c/d${}", true],
  ];
  it.each(vectors)("verifyNamespaceName(%j) 通过=%s", (value, valid) => {
    expect(verifyNamespaceName(value) === undefined).toBe(valid);
  });
});

describe("verifyLength 决策（与后端一致）", () => {
  const vectors: Array<[unknown, { min?: number; max?: number }, boolean]> = [
    [null, { min: 1, max: 10 }, true],
    ["ab", { min: 3, max: 10 }, false],
    ["abcdef", { min: 1, max: 4 }, false],
    ["abc", { min: 1, max: 5 }, true],
    ["", { min: 1, max: 5 }, false],
  ];
  it.each(vectors)("verifyLength(%j) 通过=%s", (value, opts, valid) => {
    expect(verifyLength(value, opts) === undefined).toBe(valid);
  });
});

describe("slugify / deriveSlug", () => {
  it.each([
    ["Hello World!", "hello-world"],
    ["  Foo__Bar  ", "foo-bar"],
    ["!!!", ""],
  ])("slugify(%j)=%j", (input, out) => {
    expect(slugify(input)).toBe(out);
  });

  it("deriveSlug：无法派生时返回 null", () => {
    expect(deriveSlug("!!!")).toBeNull();
    expect(deriveSlug("My Repo")).toBe("my-repo");
  });
});

describe("残留漂移（后端侧待对齐）", () => {
  it("isSlug 与后端 isSlugOrId 一致：首尾 '-' 都不允许", () => {
    expect(isSlug("a-")).toBe(false);
    expect(isSlug("-a")).toBe(false);
    expect(isSlug("a-b")).toBe(true);
    expect(verifySlug("a-") === undefined).toBe(false);
  });

  it("长度按 UTF-16 code unit 计，与后端 String.length()/@Size 一致", () => {
    expect(codeUnitLength("😀")).toBe(2);
    expect(verifyLength("😀", { max: 1 }) === undefined).toBe(false);
    const family = "👨‍👩‍👧";
    expect(codeUnitLength(family)).toBeGreaterThan(2);
  });

  it("namespaceName 空串：后端 isNamespaceName('')=false，前端 verifyNamespaceName('')=undefined（表单由 requiredText 兜底）", () => {
    expect(verifyNamespaceName("") === undefined).toBe(true);
  });
});
