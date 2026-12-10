/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
// Business-layer facade: the i18n instance lives in shared/i18n; this module only registers business messages.

import type { SupportedLocale } from "@/shared/i18n";
import { registerMessages, SUPPORTED_LOCALES } from "@/shared/i18n";

export { applyLocale, default, registerMessages } from "@/shared/i18n";
export type { SupportedLocale } from "@/shared/i18n";

function isSupportedLocale(value: string | undefined): value is SupportedLocale {
  return value !== undefined && (SUPPORTED_LOCALES as readonly string[]).includes(value);
}

const modules = import.meta.glob(["./**/*.ts", "!./**/*.test.ts", "!./index.ts"], { eager: true, import: "default" });

for (const [file, messages] of Object.entries(modules)) {
  if (file.endsWith("/index.ts")) {
    continue;
  }
  const namespace = /^\.\/([^/]+)\//.exec(file)?.[1];
  const locale = /\/([^/]+)\.ts$/.exec(file)?.[1];
  if (!namespace || !isSupportedLocale(locale)) {
    continue;
  }
  registerMessages(locale, { [namespace]: messages });
}
