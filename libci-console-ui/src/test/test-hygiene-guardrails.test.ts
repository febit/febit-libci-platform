/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
// @vitest-environment node
// Test hygiene hard line: mocks must preserve untouched exports, and component tests must not depend on
// `shallowMount` auto-stubbing or whole-barrel composable mocks that drift when the barrel grows.
import { describe, expect, it } from "vitest";
import { readSource, relPath, walkSource } from "./scan";

const SELF = "test/test-hygiene-guardrails.test.ts";
const SHALLOW_MOUNT_RE = /\bshallowMount\s*\(/;
const BARREL_MOCK_RE = /vi\.mock\(\s*["']@\/composables["']/;
const I18N_MOCK_RE = /vi\.mock\(\s*["']vue-i18n["']/;
const I18N_PARTIAL_RE = /vi\.mock\(\s*["']vue-i18n["']\s*,\s*async\s+(?:importOriginal|importActual)\b/;

describe("frontend test guardrails", () => {
  const files = walkSource({ include: /\.test\.ts$/, tests: true }).filter(file => relPath(file) !== SELF);

  it("scan covers test files across src", () => {
    expect(files.length).toBeGreaterThan(100);
    expect(files.some(file => relPath(file) === "views/project/Home/RecentCommitsWidget.test.ts")).toBe(true);
    expect(SHALLOW_MOUNT_RE.test("shallowMount(Component)")).toBe(true);
    expect(BARREL_MOCK_RE.test('vi.mock("@/composables", () => ({}))')).toBe(true);
    expect(I18N_MOCK_RE.test('vi.mock("vue-i18n", () => ({}))')).toBe(true);
    expect(I18N_PARTIAL_RE.test('vi.mock("vue-i18n", async importOriginal => ({}))')).toBe(true);
    expect(I18N_PARTIAL_RE.test('vi.mock("vue-i18n", () => ({}))')).toBe(false);
  });

  it("no shallowMount", () => {
    const violations = files.filter(file => SHALLOW_MOUNT_RE.test(readSource(file))).map(relPath);
    expect(violations, `请改用 mount + 精确 stubs：\n${violations.join("\n")}`).toEqual([]);
  });

  it("no whole @/composables barrel mocks", () => {
    const violations = files.filter(file => BARREL_MOCK_RE.test(readSource(file))).map(relPath);
    expect(violations, `barrel 增减导出不应扰动无关测试：\n${violations.join("\n")}`).toEqual([]);
  });

  it("vue-i18n mocks preserve exports", () => {
    const violations = files
      .filter(file => {
        const content = readSource(file);
        return I18N_MOCK_RE.test(content) && !I18N_PARTIAL_RE.test(content);
      })
      .map(relPath);
    expect(violations, `新增的 vue-i18n 导出会让整包 mock 失效：\n${violations.join("\n")}`).toEqual([]);
  });
});
