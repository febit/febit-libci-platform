/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { MockInstance } from "vitest";
import { afterAll, afterEach, beforeAll, beforeEach, describe, expect, it, vi } from "vitest";

// The level is fixed at module load: stub VITE_LOG_LEVEL=debug and resetModules before importing.
describe("logger", () => {
  let debug: MockInstance;
  let warn: MockInstance;
  let mod: typeof import("@/shared/utils/logger");

  beforeAll(async () => {
    vi.stubEnv("VITE_LOG_LEVEL", "debug");
    vi.resetModules();
    mod = await import("@/shared/utils/logger");
  });

  beforeEach(() => {
    debug = vi.spyOn(console, "debug").mockImplementation(() => {});
    warn = vi.spyOn(console, "warn").mockImplementation(() => {});
  });

  afterEach(() => {
    vi.restoreAllMocks();
  });

  afterAll(() => {
    vi.unstubAllEnvs();
  });

  it("adds module prefix, passes error object through", () => {
    const { logger } = mod;
    const err = new Error("boom");
    logger.warn("mod", "load failed", err);
    expect(warn).toHaveBeenCalledWith("[mod]", "load failed", err);

    logger.debug("mod", "detail", { a: 1 });
    expect(debug).toHaveBeenCalledWith("[mod]", "detail", { a: 1 });
  });
});
