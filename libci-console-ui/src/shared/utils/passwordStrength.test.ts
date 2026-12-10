/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { describe, expect, it } from "vitest";
import { evaluatePasswordStrength } from "./passwordStrength";

describe("evaluatePasswordStrength", () => {
  it("空串判最弱，提示长度与字符种类", () => {
    expect(evaluatePasswordStrength("")).toEqual({
      level: "veryWeak",
      suggestions: ["tooShort", "addVariety"],
    });
  });

  it("常见密码与含常见片段的口令判最弱", () => {
    expect(evaluatePasswordStrength("password")).toEqual({
      level: "veryWeak",
      suggestions: ["avoidCommon", "addVariety"],
    });
    expect(evaluatePasswordStrength("P@ssw0rd2026!")).toEqual({
      level: "veryWeak",
      suggestions: ["avoidCommon"],
    });
  });

  it("长度不足判最弱", () => {
    expect(evaluatePasswordStrength("Xk7mQ2p")).toEqual({
      level: "veryWeak",
      suggestions: ["tooShort"],
    });
  });

  it("连续与键盘序列被降级", () => {
    expect(evaluatePasswordStrength("3456789")).toEqual({
      level: "veryWeak",
      suggestions: ["tooShort", "avoidSequence"],
    });
    expect(evaluatePasswordStrength("mnopqrst")).toEqual({
      level: "veryWeak",
      suggestions: ["avoidSequence", "addVariety"],
    });
  });

  it("重复字符与重复片段被降级", () => {
    expect(evaluatePasswordStrength("aaaaaaaaaa")).toEqual({
      level: "veryWeak",
      suggestions: ["avoidRepeat", "addVariety"],
    });
    expect(evaluatePasswordStrength("abcabcabc")).toEqual({
      level: "veryWeak",
      suggestions: ["avoidRepeat", "addVariety"],
    });
  });

  it("包含用户名等个人信息被降级", () => {
    expect(evaluatePasswordStrength("admin2026", ["admin"])).toEqual({
      level: "veryWeak",
      suggestions: ["avoidPersonal", "addVariety"],
    });
    // Personal info shorter than 3 chars is ignored: innocent matches must not penalize.
    expect(evaluatePasswordStrength("Xk7mQ2pLr", ["ab"]).level).toBe("fair");
  });

  it("长度与字符种类递进：weak / fair / strong", () => {
    expect(evaluatePasswordStrength("mfx7q2plr").level).toBe("weak");
    expect(evaluatePasswordStrength("mfx7q2plr").suggestions).toEqual(["addVariety"]);
    expect(evaluatePasswordStrength("Xk7mQ2pLr").level).toBe("fair");
    expect(evaluatePasswordStrength("Xk7mQ2pLr").suggestions).toEqual(["lengthen"]);
    expect(evaluatePasswordStrength("Tr0ub4dor&3xyz")).toEqual({ level: "strong", suggestions: [] });
  });

  it("长口令短语判强（长度优先于字符种类）", () => {
    expect(evaluatePasswordStrength("correct horse battery staple")).toEqual({
      level: "strong",
      suggestions: [],
    });
  });

  it("建议按优先级取前两条，不做清单", () => {
    const result = evaluatePasswordStrength("111111");
    expect(result.level).toBe("veryWeak");
    expect(result.suggestions).toEqual(["tooShort", "avoidCommon"]);
  });
});
