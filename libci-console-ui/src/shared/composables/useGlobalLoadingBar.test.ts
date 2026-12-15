/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { LoadingBarApi } from "naive-ui";
import { describe, expect, it, vi } from "vitest";
import { registerGlobalLoadingBar, useGlobalLoadingBar } from "./useGlobalLoadingBar";

describe("useGlobalLoadingBar (module singleton + fallback)", () => {
  it("returns noop implementation when unregistered, methods callable without throwing", () => {
    const bar = useGlobalLoadingBar();
    expect(() => {
      bar.start();
      bar.finish();
      bar.error();
    }).not.toThrow();
  });

  it("returns the custom instance after registration", () => {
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
