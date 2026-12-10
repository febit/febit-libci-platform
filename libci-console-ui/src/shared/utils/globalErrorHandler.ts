/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { App } from "vue";
import { errorDigest } from "@/shared/http/error";
import { logger } from "@/shared/utils/logger";

export function vueErrorHandler(err: unknown, _instance: unknown, info: string): void {
  logger.error("vue", `Component error: ${info}`, errorDigest(err));
}

export function windowErrorHandler(
  message: string | Event,
  source?: string,
  lineno?: number,
  colno?: number,
  error?: Error,
): void {
  const where = source ? ` @ ${source}:${lineno}:${colno}` : "";
  logger.error("window", `Uncaught script error${where}`, errorDigest(error ?? message));
}

export function rejectionHandler(event: PromiseRejectionEvent): void {
  logger.error("unhandledrejection", "Unhandled promise rejection", errorDigest(event.reason));
}

let installed = false;

/** Idempotent: repeated installs must not double-register the handlers. */
export function installGlobalErrorHandlers(app?: App): void {
  if (installed || typeof window === "undefined") {
    return;
  }
  installed = true;
  if (app) {
    app.config.errorHandler = vueErrorHandler;
  }
  window.onerror = windowErrorHandler;
  window.addEventListener("unhandledrejection", rejectionHandler);
}

// HMR resets `installed` and bypasses the guard: remove the previous listeners on dispose.
if (import.meta.hot) {
  import.meta.hot.dispose(() => {
    window.removeEventListener("unhandledrejection", rejectionHandler);
    window.onerror = null;
  });
}
