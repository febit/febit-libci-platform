/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { describe, expect, it } from "vitest";
import hljs from "@/shared/utils/highlight";

describe("highlight（highlight.js 全局实例 + 语言注册）", () => {
  it("导出默认实例即 highlight.js 实例", () => {
    expect(typeof hljs.highlight).toBe("function");
    expect(typeof hljs.getLanguage).toBe("function");
    expect(typeof hljs.registerLanguage).toBe("function");
  });

  it("集中注册的语言可用：bash / json / yaml / ini（含 toml 别名）", () => {
    expect(hljs.getLanguage("bash")).toBeTruthy();
    expect(hljs.getLanguage("json")).toBeTruthy();
    expect(hljs.getLanguage("yaml")).toBeTruthy();
    expect(hljs.getLanguage("ini")).toBeTruthy();
    expect(hljs.getLanguage("toml")).toBeTruthy();
  });

  it("未注册的语言不可解析（避免误判）", () => {
    expect(hljs.getLanguage("python")).toBeUndefined();
  });

  it("可对已注册语言高亮，返回含 value 的结果", () => {
    const out = hljs.highlight("ls -la", { language: "bash" });
    expect(typeof out.value).toBe("string");
    expect(out.value.length).toBeGreaterThan(0);
  });
});
