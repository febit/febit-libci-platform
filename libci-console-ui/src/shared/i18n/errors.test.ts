/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { describe, expect, it, vi } from "vitest";

import { resolveErrorMessage } from "@/shared/i18n/errors";

vi.mock("@/shared/i18n", async () => {
  const { mockSharedI18n } = await import("@/test-utils/i18n");
  return mockSharedI18n({
    te: (key: string) => key === "error.conflict" || key === "error.CLIENT_ERROR",
    t: (key: string) => `MSG:${key}`,
  });
});

describe("resolveErrorMessage", () => {
  it("resolves a known error code to its i18n message", () => {
    expect(resolveErrorMessage("conflict", "fallback")).toBe("MSG:error.conflict");
  });

  it("falls back when the code has no translation", () => {
    expect(resolveErrorMessage("unknown_code", "fallback text")).toBe("fallback text");
  });

  // CLIENT_ERROR carries the only clue: the generic copy must not override its message.
  it("keeps real message for CLIENT_ERROR", () => {
    expect(resolveErrorMessage("CLIENT_ERROR", "Cannot read properties of undefined")).toBe(
      "Cannot read properties of undefined",
    );
  });
});
