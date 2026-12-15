/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { describe, expect, it } from "vitest";
import { mergeActivityFilters, pickFromEnum } from "./filterCodec";

describe("mergeActivityFilters / pickFromEnum", () => {
  const severity = { critical: {}, elevated: {}, normal: {} };
  const status = { success: {}, failed: {} };
  const actorType = { user: {}, system: {} };

  it("pickFromEnum picks selected keys, null if none match", () => {
    const picked = new Set(["critical", "success", "user"]);
    expect(pickFromEnum(severity, picked)).toEqual(["critical"]);
    expect(pickFromEnum(status, picked)).toEqual(["success"]);
    expect(pickFromEnum(actorType, picked)).toEqual(["user"]);
    expect(pickFromEnum(severity, new Set(["x"]))).toBeNull();
  });

  it("merge -> split -> merge keeps order and content", () => {
    const filters = { severities: ["critical"], outcomes: ["success"], actorTypes: ["user"] };
    const merged = mergeActivityFilters(filters);
    expect(merged).toEqual(["critical", "success", "user"]);
    const picked = new Set(merged);
    expect(pickFromEnum(severity, picked)).toEqual(["critical"]);
    expect(pickFromEnum(status, picked)).toEqual(["success"]);
    expect(pickFromEnum(actorType, picked)).toEqual(["user"]);
  });
});
