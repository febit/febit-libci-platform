/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { describe, expect, it, vi } from "vitest";
import { effectScope } from "vue";
import { useThemeMode } from "./useThemeMode";

function withScope<T>(fn: () => T): T {
  const scope = effectScope();
  let result!: T;
  scope.run(() => {
    result = fn();
  });
  return result;
}

describe("useThemeMode（读取 / 监听 data-theme）", () => {
  it("未声明 data-theme → 默认 light", () => {
    delete (document.documentElement.dataset as Record<string, string>).theme;
    const mode = withScope(() => useThemeMode());
    expect(mode.value).toBe("light");
  });

  it("data-theme=dark → dark", () => {
    document.documentElement.dataset.theme = "dark";
    const mode = withScope(() => useThemeMode());
    expect(mode.value).toBe("dark");
    delete (document.documentElement.dataset as Record<string, string>).theme;
  });

  it("mutationObserver：属性变化后 mode 同步更新", async () => {
    delete (document.documentElement.dataset as Record<string, string>).theme;
    const mode = withScope(() => useThemeMode());
    expect(mode.value).toBe("light");

    document.documentElement.dataset.theme = "dark";
    await vi.waitFor(() => expect(mode.value).toBe("dark"));
    delete (document.documentElement.dataset as Record<string, string>).theme;
  });
});
