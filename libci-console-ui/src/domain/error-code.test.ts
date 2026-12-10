/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { describe, expect, it } from "vitest";

import { isConflictError } from "@/domain/error-code";

describe("isConflictError", () => {
  it("returns true for conflict codes", () => {
    expect(isConflictError({ code: "CONSOLE_NAME_CONFLICT" })).toBe(true);
    expect(isConflictError({ code: "ISSUED_CREDENTIAL_ROTATION_CONFLICT" })).toBe(true);
    expect(isConflictError({ code: "PERSISTENCE_DB_UNIQUE_CONFLICT" })).toBe(true);
    expect(isConflictError({ code: "CONSOLE_MEMBER_LAST_OWNER" })).toBe(true);
  });

  it("returns false for any other code", () => {
    expect(isConflictError({ code: "not_found" })).toBe(false);
    expect(isConflictError({ code: "boom" })).toBe(false);
    expect(isConflictError({ code: "" })).toBe(false);
  });
});
