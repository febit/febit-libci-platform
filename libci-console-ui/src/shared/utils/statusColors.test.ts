/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { STATUS_COLOR_VARS, STATUS_COLORS } from "@/shared/utils/statusColors";
import { describe, expect, it } from "vitest";

describe("shared/utils/statusColors", () => {
  it("hex and CSS variable keys align, hex values are valid colors", () => {
    expect(Object.keys(STATUS_COLORS).sort()).toEqual(Object.keys(STATUS_COLOR_VARS).sort());

    for (const [key, color] of Object.entries(STATUS_COLORS)) {
      expect(color, key).toMatch(/^#[0-9a-f]{6}$/i);
      expect(STATUS_COLOR_VARS[key as keyof typeof STATUS_COLOR_VARS], key).toMatch(/^var\(--libci-color-/);
    }
  });
});
