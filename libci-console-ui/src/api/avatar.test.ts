/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { describe, expect, it } from "vitest";

import { avatarUrl } from "@/api/avatar";

describe("avatarUrl", () => {
  it("version busts cache and picks tier", () => {
    expect(avatarUrl("project", 7, 3, 64)).toBe("/api/v1/projects/7/avatar?rev=3&size=64");
    expect(avatarUrl("account", 1, undefined)).toBe("/api/v1/accounts/1/avatar?rev=0&size=64");
    expect(avatarUrl("project-space", 9, 5, 256)).toBe("/api/v1/project-spaces/9/avatar?rev=5&size=256");
  });
});
