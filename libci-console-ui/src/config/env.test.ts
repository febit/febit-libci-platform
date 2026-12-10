/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { resolveDevkitEnabled } from "./env";

describe("validateEnv", () => {
  beforeEach(() => {
    vi.resetModules();
  });

  afterEach(() => {
    vi.unstubAllEnvs();
    vi.restoreAllMocks();
  });

  it("空串 VITE_API_BASE 进入错误分支，不再静默回退", async () => {
    vi.stubEnv("VITE_APP_ENV", "development");
    vi.stubEnv("VITE_API_BASE", "");
    vi.stubEnv("PROD", true);
    const { logger } = await import("@/shared/utils/logger");
    const error = vi.spyOn(logger, "error").mockImplementation(() => {});
    const { validateEnv } = await import("./env");
    const title = document.title;
    const body = document.body.innerHTML;

    try {
      expect(() => validateEnv()).toThrow(/VITE_API_BASE is an empty string/);
    } finally {
      document.title = title;
      document.body.innerHTML = body;
    }
    expect(error).toHaveBeenCalledWith("env", "Environment validation failed", [
      "VITE_API_BASE is an empty string, will use default /api/v1",
    ]);
  });
});

describe("resolveDevkitEnabled", () => {
  it("生产构建忽略 ?devkit", () => {
    expect(resolveDevkitEnabled("production", "false", true)).toBe(false);
  });

  it("build:test 与 development 保留 ?devkit", () => {
    expect(resolveDevkitEnabled("test", "false", true)).toBe(true);
    expect(resolveDevkitEnabled("development", "false", true)).toBe(true);
  });

  it("无 query 且未显式开启时不启用", () => {
    expect(resolveDevkitEnabled("production", "false", false)).toBe(false);
    expect(resolveDevkitEnabled("test", "false", false)).toBe(false);
  });

  it("构建期开关 VITE_DEVKIT=true 在任何模式生效", () => {
    expect(resolveDevkitEnabled("production", "true", false)).toBe(true);
  });

  it("自定义 mode 不开放 query 覆盖", () => {
    expect(resolveDevkitEnabled("staging", "false", true)).toBe(false);
  });
});
