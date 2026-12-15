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

describe("verifySlug matches backend isSlugOrId (lowercase ASCII)", () => {
  const vectors: Array<[string, boolean]> = [
    ["a-b", true],
    ["a1-b2", true],
    ["123", true],
    ["-a", false],
    ["a-", false],
    ["a_b", false],
    ["a b", false],
  ];
  it.each(vectors)("verifySlug(%j) pass=%s", (value, valid) => {
    expect(verifySlug(value) === undefined).toBe(valid);
  });
});

describe("verifyRepoPath allows slash-separated slug segments", () => {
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
  it.each(vectors)("verifyRepoPath(%j) pass=%s", (value, valid) => {
    expect(verifyRepoPath(value) === undefined).toBe(valid);
    expect(isRepoPath(value)).toBe(valid);
  });
});

describe("maxCount matches backend @Size(List) (element count)", () => {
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

describe("verifyName matches backend verifyName", () => {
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
  it.each(vectors)("verifyName(%j) pass=%s", (value, valid) => {
    expect(verifyName(value) === undefined).toBe(valid);
  });
});

describe("verifyNamespaceName matches backend isNamespaceName (non-empty)", () => {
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
  it.each(vectors)("verifyNamespaceName(%j) pass=%s", (value, valid) => {
    expect(verifyNamespaceName(value) === undefined).toBe(valid);
  });
});

describe("verifyLength decision (matches backend)", () => {
  const vectors: Array<[unknown, { min?: number; max?: number }, boolean]> = [
    [null, { min: 1, max: 10 }, true],
    ["ab", { min: 3, max: 10 }, false],
    ["abcdef", { min: 1, max: 4 }, false],
    ["abc", { min: 1, max: 5 }, true],
    ["", { min: 1, max: 5 }, false],
  ];
  it.each(vectors)("verifyLength(%j) pass=%s", (value, opts, valid) => {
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

  it("deriveSlug returns null when impossible", () => {
    expect(deriveSlug("!!!")).toBeNull();
    expect(deriveSlug("My Repo")).toBe("my-repo");
  });
});

describe("remaining drift (backend alignment pending)", () => {
  it("isSlug matches backend isSlugOrId: no leading/trailing '-'", () => {
    expect(isSlug("a-")).toBe(false);
    expect(isSlug("-a")).toBe(false);
    expect(isSlug("a-b")).toBe(true);
    expect(verifySlug("a-") === undefined).toBe(false);
  });

  it("length counts UTF-16 code units, matches backend String.length()/@Size", () => {
    expect(codeUnitLength("😀")).toBe(2);
    expect(verifyLength("😀", { max: 1 }) === undefined).toBe(false);
    const family = "👨‍👩‍👧";
    expect(codeUnitLength(family)).toBeGreaterThan(2);
  });

  it("namespaceName empty: backend isNamespaceName('')=false, frontend verifyNamespaceName('')=undefined (form uses requiredText)", () => {
    expect(verifyNamespaceName("") === undefined).toBe(true);
  });
});
