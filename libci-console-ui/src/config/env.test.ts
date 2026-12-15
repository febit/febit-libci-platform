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

  it("empty VITE_API_BASE errors instead of silent fallback", async () => {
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
  it("production build ignores ?devkit", () => {
    expect(resolveDevkitEnabled("production", "false", true)).toBe(false);
  });

  it("build:test and development keep ?devkit", () => {
    expect(resolveDevkitEnabled("test", "false", true)).toBe(true);
    expect(resolveDevkitEnabled("development", "false", true)).toBe(true);
  });

  it("no query and not enabled explicitly -> off", () => {
    expect(resolveDevkitEnabled("production", "false", false)).toBe(false);
    expect(resolveDevkitEnabled("test", "false", false)).toBe(false);
  });

  it("works in any mode with VITE_DEVKIT=true", () => {
    expect(resolveDevkitEnabled("production", "true", false)).toBe(true);
  });

  it("custom mode does not allow query override", () => {
    expect(resolveDevkitEnabled("staging", "false", true)).toBe(false);
  });
});
