/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { describe, expect, it } from "vitest";
import {
  BOOL_BINDING,
  BOOL_KEYS,
  CI_DEFAULTS,
  clearedDefaults,
  defaultProtectedRefs,
  FIELD_OF_KEY,
  isSameSubmission,
  parseProtectedRefs,
  parseServerValue,
} from "./ciSettingsFields";

describe("ciSettingsFields (CI settings field mapping and parsing)", () => {
  it("each key maps to a unique field, booleans match BOOL_BINDING", () => {
    const fields = Object.values(FIELD_OF_KEY);

    expect(fields).toHaveLength(9);
    expect(new Set(fields).size).toBe(9);
    for (const key of BOOL_KEYS) {
      expect(FIELD_OF_KEY[key]).toBe(BOOL_BINDING[key].field);
    }
  });

  it("defaults match backend CiOption.Defaults", () => {
    expect(CI_DEFAULTS).toEqual({
      REPO_CONFIG_PATH: ".libci.yaml",
      REPO_DEFAULT_BRANCH: "main",
      REPO_GIT_DEPTH: 50,
      WORKFLOW_BUILD_TIMEOUT: 3600,
    });
  });

  it("save refill: text/number uses normalized value", () => {
    expect(parseServerValue("REPO_CONFIG_PATH", ".libci.yaml")).toBe(".libci.yaml");
    expect(parseServerValue("REPO_DEFAULT_BRANCH", "main")).toBe("main");
    expect(parseServerValue("REPO_GIT_DEPTH", 50)).toBe(50);
    expect(parseServerValue("WORKFLOW_BUILD_TIMEOUT", "3600")).toBe(3600);
    expect(parseServerValue("REPO_CONFIG_PATH", null)).toBe("");
    expect(parseServerValue("REPO_GIT_DEPTH", "abc")).toBeNull();
  });

  it("save refill: boolean uses normalized string, missing uses option default", () => {
    expect(parseServerValue("RUNNERS_SHARED_ENABLED", true)).toBe(true);
    expect(parseServerValue("WORKFLOW_AUTO_CANCEL", "false")).toBe(false);
    expect(parseServerValue("RUNNERS_SHARED_ENABLED", undefined)).toBe(BOOL_BINDING.RUNNERS_SHARED_ENABLED.fallback);
    expect(parseServerValue("FEATURE_AUTO_DEVOPS", undefined)).toBe(false);
  });

  it("save refill: protected refs parse JSON, bad data falls back without throwing", () => {
    expect(parseServerValue("REPO_PROTECTED_REFS", '[{"pattern":"release/*","matchType":"GLOB"}]')).toEqual([
      { pattern: "release/*", matchType: "GLOB" },
    ]);
    expect(parseServerValue("REPO_PROTECTED_REFS", "not-json")).toEqual([{ pattern: "", matchType: "EXACT" }]);
    expect(parseProtectedRefs("[]")).toEqual([{ pattern: "", matchType: "EXACT" }]);
  });

  it("in-flight check: refill only when value matches submission", () => {
    expect(isSameSubmission("REPO_CONFIG_PATH", "X", "X")).toBe(true);
    expect(isSameSubmission("REPO_CONFIG_PATH", "Y", "X")).toBe(false);
    expect(isSameSubmission("REPO_CONFIG_PATH", "", null)).toBe(true);

    expect(isSameSubmission("REPO_GIT_DEPTH", 50, 50)).toBe(true);
    expect(isSameSubmission("REPO_GIT_DEPTH", 51, 50)).toBe(false);

    expect(isSameSubmission("WORKFLOW_AUTO_CANCEL", false, false)).toBe(true);
    expect(isSameSubmission("WORKFLOW_AUTO_CANCEL", true, false)).toBe(false);

    const submitted = [{ pattern: "release/*", matchType: "GLOB" as const }];
    expect(
      isSameSubmission("REPO_PROTECTED_REFS", [...submitted, { pattern: "", matchType: "EXACT" as const }], submitted),
    ).toBe(true);
    expect(isSameSubmission("REPO_PROTECTED_REFS", defaultProtectedRefs(), null)).toBe(true);
    expect(isSameSubmission("REPO_PROTECTED_REFS", [{ pattern: "hotfix/*", matchType: "GLOB" }], submitted)).toBe(
      false,
    );
  });

  it("clear on delete: only deletable keys get defaults, arrays are fresh", () => {
    expect(clearedDefaults("REPO_CONFIG_PATH")).toEqual({ configPath: "" });
    expect(clearedDefaults("REPO_GIT_DEPTH")).toEqual({ gitDepth: null });
    expect(clearedDefaults("RUNNERS_SHARED_ENABLED")).toBeUndefined();

    const first = clearedDefaults("REPO_PROTECTED_REFS");
    const second = clearedDefaults("REPO_PROTECTED_REFS");
    expect(first).toEqual({ protectedRefs: [{ pattern: "", matchType: "EXACT" }] });
    expect(first!.protectedRefs).not.toBe(second!.protectedRefs);
  });
});
