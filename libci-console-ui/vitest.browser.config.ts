/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { playwright } from "@vitest/browser-playwright";
import { configDefaults, defineConfig, mergeConfig } from "vitest/config";
import { baseConfig } from "./vite.config.ts";

const base = mergeConfig(
  baseConfig,
  defineConfig({
    test: {
      include: ["src/**/*.browser.test.ts"],
      css: true,
      browser: {
        enabled: true,
        headless: true,
        provider: playwright(),
        screenshotFailures: false,
        viewport: { width: 1280, height: 800 },
        instances: [{ browser: "chromium" }],
      },
    },
  }),
);

export default defineConfig({
  ...base,
  test: { ...base.test, exclude: [...configDefaults.exclude] },
});
