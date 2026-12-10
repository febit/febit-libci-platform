/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { LoadingBarApi } from "naive-ui";
import { describe, expect, it, vi } from "vitest";
import { registerGlobalLoadingBar, useGlobalLoadingBar } from "./useGlobalLoadingBar";

describe("useGlobalLoadingBar（模块级单例 + 降级）", () => {
  it("未注册时返回 noop 实现，方法可调用不抛错", () => {
    const bar = useGlobalLoadingBar();
    expect(() => {
      bar.start();
      bar.finish();
      bar.error();
    }).not.toThrow();
  });

  it("注册自定义实例后返回该实例", () => {
    const startFn = vi.fn();
    const fake = {
      start: startFn,
      finish: vi.fn(),
      error: vi.fn(),
    } as unknown as LoadingBarApi;
    registerGlobalLoadingBar(fake);
    expect(useGlobalLoadingBar()).toBe(fake);
    useGlobalLoadingBar().start();
    expect(startFn).toHaveBeenCalledTimes(1);
  });
});
