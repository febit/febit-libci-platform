/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { fnv1aHash } from "@/shared/utils/hash";
import { describe, expect, it } from "vitest";

describe("shared/utils/hash", () => {
  it("hash is stable and case-sensitive", () => {
    expect(fnv1aHash("")).toBe(2166136261);
    const hash = fnv1aHash("Alice");
    expect(hash).toBe(fnv1aHash("Alice"));
    expect(hash).not.toBe(fnv1aHash("alice"));
  });
});
