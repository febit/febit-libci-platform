/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { describe, expect, it } from "vitest";
import { evaluatePasswordStrength } from "./passwordStrength";

describe("evaluatePasswordStrength", () => {
  it("empty string is very weak", () => {
    expect(evaluatePasswordStrength("")).toEqual({
      level: "veryWeak",
      suggestions: ["tooShort", "addVariety"],
    });
  });

  it("common passwords score very weak", () => {
    expect(evaluatePasswordStrength("password")).toEqual({
      level: "veryWeak",
      suggestions: ["avoidCommon", "addVariety"],
    });
    expect(evaluatePasswordStrength("P@ssw0rd2026!")).toEqual({
      level: "veryWeak",
      suggestions: ["avoidCommon"],
    });
  });

  it("short password is very weak", () => {
    expect(evaluatePasswordStrength("Xk7mQ2p")).toEqual({
      level: "veryWeak",
      suggestions: ["tooShort"],
    });
  });

  it("sequences and keyboard walks are penalized", () => {
    expect(evaluatePasswordStrength("3456789")).toEqual({
      level: "veryWeak",
      suggestions: ["tooShort", "avoidSequence"],
    });
    expect(evaluatePasswordStrength("mnopqrst")).toEqual({
      level: "veryWeak",
      suggestions: ["avoidSequence", "addVariety"],
    });
  });

  it("repeated chars/fragments are penalized", () => {
    expect(evaluatePasswordStrength("aaaaaaaaaa")).toEqual({
      level: "veryWeak",
      suggestions: ["avoidRepeat", "addVariety"],
    });
    expect(evaluatePasswordStrength("abcabcabc")).toEqual({
      level: "veryWeak",
      suggestions: ["avoidRepeat", "addVariety"],
    });
  });

  it("personal info is penalized", () => {
    expect(evaluatePasswordStrength("admin2026", ["admin"])).toEqual({
      level: "veryWeak",
      suggestions: ["avoidPersonal", "addVariety"],
    });
    // Personal info shorter than 3 chars is ignored: innocent matches must not penalize.
    expect(evaluatePasswordStrength("Xk7mQ2pLr", ["ab"]).level).toBe("fair");
  });

  it("length and variety progress: weak / fair / strong", () => {
    expect(evaluatePasswordStrength("mfx7q2plr").level).toBe("weak");
    expect(evaluatePasswordStrength("mfx7q2plr").suggestions).toEqual(["addVariety"]);
    expect(evaluatePasswordStrength("Xk7mQ2pLr").level).toBe("fair");
    expect(evaluatePasswordStrength("Xk7mQ2pLr").suggestions).toEqual(["lengthen"]);
    expect(evaluatePasswordStrength("Tr0ub4dor&3xyz")).toEqual({ level: "strong", suggestions: [] });
  });

  it("long passphrase is strong", () => {
    expect(evaluatePasswordStrength("correct horse battery staple")).toEqual({
      level: "strong",
      suggestions: [],
    });
  });

  it("suggestions cap at two", () => {
    const result = evaluatePasswordStrength("111111");
    expect(result.level).toBe("veryWeak");
    expect(result.suggestions).toEqual(["tooShort", "avoidCommon"]);
  });
});
