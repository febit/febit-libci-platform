/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { applyThemeMode, readThemeMode } from "@/shared/utils/theme";
import { afterEach, describe, expect, it } from "vitest";

describe("shared/utils/theme", () => {
  afterEach(() => {
    document.documentElement.removeAttribute("data-theme");
  });

  it("readThemeMode accepts only data-theme=dark", () => {
    expect(readThemeMode()).toBe("light");
    document.documentElement.dataset.theme = "dark";
    expect(readThemeMode()).toBe("dark");
    document.documentElement.dataset.theme = "unknown";
    expect(readThemeMode()).toBe("light");
  });

  it("applyThemeMode sets shared data-theme", () => {
    applyThemeMode("dark");
    expect(document.documentElement.getAttribute("data-theme")).toBe("dark");
    applyThemeMode("light");
    expect(document.documentElement.getAttribute("data-theme")).toBe("light");
  });
});
