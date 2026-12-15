/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { describe, expect, it } from "vitest";
import hljs from "@/shared/utils/highlight";

describe("highlight (highlight.js instance + language registration)", () => {
  it("default export is highlight.js instance", () => {
    expect(typeof hljs.highlight).toBe("function");
    expect(typeof hljs.getLanguage).toBe("function");
    expect(typeof hljs.registerLanguage).toBe("function");
  });

  it("registered languages available: bash / json / yaml / ini (toml alias)", () => {
    expect(hljs.getLanguage("bash")).toBeTruthy();
    expect(hljs.getLanguage("json")).toBeTruthy();
    expect(hljs.getLanguage("yaml")).toBeTruthy();
    expect(hljs.getLanguage("ini")).toBeTruthy();
    expect(hljs.getLanguage("toml")).toBeTruthy();
  });

  it("unregistered language cannot be parsed", () => {
    expect(hljs.getLanguage("python")).toBeUndefined();
  });

  it("highlights registered language, returns value", () => {
    const out = hljs.highlight("ls -la", { language: "bash" });
    expect(typeof out.value).toBe("string");
    expect(out.value.length).toBeGreaterThan(0);
  });
});
