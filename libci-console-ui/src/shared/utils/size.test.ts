/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { describe, expect, it } from "vitest";
import { formatBytes } from "./size";

describe("formatBytes", () => {
  it("空/负值返回 —，0 字节是合法大小", () => {
    expect(formatBytes(null)).toBe("—");
    expect(formatBytes(undefined)).toBe("—");
    expect(formatBytes(0)).toBe("0 B");
    expect(formatBytes(-1)).toBe("—");
  });

  it("b 级不残留小数", () => {
    expect(formatBytes(1)).toBe("1 B");
    expect(formatBytes(512)).toBe("512 B");
  });

  it("kB/MB：<10 保留 1 位小数，>=10 取整，并去掉 .0", () => {
    expect(formatBytes(1024)).toBe("1 KB");
    expect(formatBytes(1536)).toBe("1.5 KB");
    expect(formatBytes(10 * 1024)).toBe("10 KB");
    expect(formatBytes(1024 * 1024)).toBe("1 MB");
    expect(formatBytes(15 * 1024 * 1024)).toBe("15 MB");
  });

  it("tB 为上限单位", () => {
    expect(formatBytes(1024 ** 4)).toBe("1 TB");
  });
});
