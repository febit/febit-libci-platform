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
  it("key 直取优先于 value 反查", () => {
    expect(enumKeyOf(OPTIONS, "ONLINE")).toBe("ONLINE");
  });

  it("真实值反查到 key", () => {
    expect(enumKeyOf(OPTIONS, 10)).toBe("NUMERIC");
    expect(enumKeyOf(OPTIONS, 0)).toBe("ZERO");
    expect(enumKeyOf(OPTIONS, false)).toBe("OFF");
  });

  it("数值与字符串形式解析一致", () => {
    expect(enumKeyOf(OPTIONS, "10")).toBe("NUMERIC");
    expect(enumKeyOf(OPTIONS, "0")).toBe("ZERO");
    expect(enumKeyOf(OPTIONS, "false")).toBe("OFF");
  });

  it("空值与未知值返回 null", () => {
    expect(enumKeyOf(OPTIONS, null)).toBeNull();
    expect(enumKeyOf(OPTIONS, undefined)).toBeNull();
    expect(enumKeyOf(OPTIONS, "GHOST")).toBeNull();
  });
});
