/*
 * Copyright 2026-present febit.org (support@febit.org)
 * SPDX-License-Identifier: Apache-2.0
 */
import type { EnumItem } from "@/domain/enums";
import { enumKeyOf } from "@/domain/enums";
import { describe, expect, it } from "vitest";

const OPTIONS = {
  ONLINE: { label: () => "Online" },
  NUMERIC: { value: 10, label: () => "Numeric" },
  ZERO: { value: 0, label: () => "Zero" },
  OFF: { value: false, label: () => "Off" },
} as unknown as Record<string, EnumItem>;

describe("domain/enums", () => {
  it("key lookup takes priority over value reverse lookup", () => {
    expect(enumKeyOf(OPTIONS, "ONLINE")).toBe("ONLINE");
  });

  it("reverse lookup finds key from value", () => {
    expect(enumKeyOf(OPTIONS, 10)).toBe("NUMERIC");
    expect(enumKeyOf(OPTIONS, 0)).toBe("ZERO");
    expect(enumKeyOf(OPTIONS, false)).toBe("OFF");
  });

  it("numeric and string forms resolve alike", () => {
    expect(enumKeyOf(OPTIONS, "10")).toBe("NUMERIC");
    expect(enumKeyOf(OPTIONS, "0")).toBe("ZERO");
    expect(enumKeyOf(OPTIONS, "false")).toBe("OFF");
  });

  it("empty and unknown values return null", () => {
    expect(enumKeyOf(OPTIONS, null)).toBeNull();
    expect(enumKeyOf(OPTIONS, undefined)).toBeNull();
    expect(enumKeyOf(OPTIONS, "GHOST")).toBeNull();
  });
});
