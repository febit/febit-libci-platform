/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { describe, expect, it, vi } from "vitest";

import { refIconOf } from "@/components/meta/gitRef";

vi.mock("@/shared/i18n", async () => {
  const { mockSharedI18n } = await import("@/test-utils/i18n");
  return mockSharedI18n();
});

const SHA = "a1b2c3d4e5f60718293a4b5c6d7e8f9012345678";

describe("refIconOf", () => {
  it("resolves an icon per ref kind", () => {
    expect(refIconOf("refs/tags/v1.0")).toBeTruthy();
    expect(refIconOf("refs/heads/main")).toBeTruthy();
    expect(refIconOf(SHA)).toBeTruthy();
  });
});
