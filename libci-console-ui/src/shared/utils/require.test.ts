/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { requireValue } from "@/shared/utils/require";
import { describe, expect, it } from "vitest";

describe("shared/utils/require", () => {
  it("returns value, throws caller's failure when empty", () => {
    const value = { id: 1 };
    expect(requireValue(value, "missing")).toBe(value);
    expect(() => requireValue(null, "missing")).toThrow("missing");

    const domainError = new Error("domain failure");
    expect(() => requireValue(undefined, domainError)).toThrow(domainError);
    try {
      requireValue(undefined, domainError);
    } catch (caught) {
      expect(caught).toBe(domainError);
    }
  });
});
