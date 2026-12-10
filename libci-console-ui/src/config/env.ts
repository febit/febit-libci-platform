/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { logger } from "@/shared/utils/logger";

export type AppEnv = "development" | "test" | "production";

function resolveAppEnv(rawEnv: string | undefined): AppEnv {
  if (rawEnv === "development" || rawEnv === "test" || rawEnv === "production") {
    return rawEnv;
  }
  return import.meta.env.DEV ? "development" : "production";
}

export const appEnv: AppEnv = resolveAppEnv(import.meta.env.VITE_APP_ENV);

export const isDev = appEnv === "development";

// Production bundles must not expose a URL-triggered debug panel.
export function resolveDevkitEnabled(mode: string, viteDevkit: string | undefined, queryOverride: boolean): boolean {
  if (viteDevkit === "true") {
    return true;
  }
  return (mode === "development" || mode === "test") && queryOverride;
}

const devkitQueryOverride = new URLSearchParams(window.location.search).has("devkit");
export const devkitEnabled = resolveDevkitEnabled(
  import.meta.env.MODE,
  import.meta.env.VITE_DEVKIT,
  devkitQueryOverride,
);

export const apiBase: string = import.meta.env.VITE_API_BASE || "/api/v1";

export function validateEnv(): void {
  const errors: string[] = [];

  if (!import.meta.env.VITE_APP_ENV) {
    errors.push(`VITE_APP_ENV not set, fell back to ${appEnv}`);
  } else if (import.meta.env.VITE_APP_ENV !== appEnv) {
    if (import.meta.env.DEV) {
      logger.warn(
        "env",
        `VITE_APP_ENV="${import.meta.env.VITE_APP_ENV}" 不是合法值（允许 development/test/production），已回退为 ${appEnv}`,
      );
    }
  }

  if (import.meta.env.VITE_API_BASE === undefined) {
    if (import.meta.env.DEV) {
      logger.info("env", "VITE_API_BASE is not set, falling back to /api/v1");
    }
  } else if (import.meta.env.VITE_API_BASE === "") {
    errors.push("VITE_API_BASE is an empty string, will use default /api/v1");
  }

  if (errors.length > 0) {
    logger.error("env", "Environment validation failed", errors);
    if (import.meta.env.PROD) {
      const msg = `Missing critical environment variables: ${errors.join("; ")}`;
      document.title = "Configuration error";
      document.body.innerHTML = `<div style="padding:48px;font-family:system-ui;color:#c0392b"><h2>Configuration error</h2><p>${msg}</p></div>`;
      throw new Error(msg);
    }
  }
}
