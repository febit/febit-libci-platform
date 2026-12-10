/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */

// Locale modules are discovered via import.meta.glob: never hand-list them.
export interface LocaleModule {
  /** Display label for test names. */
  label: string;
  /** Top-level namespace for key prefixing; "shared" for the shared locale pair (keys have no prefix). */
  namespace: string;
  /** "en-US" / "zh-CN" — the file name without extension. */
  locale: string;
  messages: Record<string, unknown>;
}

const bizModules = import.meta.glob(["../i18n/**/*.ts", "!../i18n/**/*.test.ts", "!../i18n/index.ts"], {
  eager: true,
  import: "default",
});
const sharedModules = import.meta.glob("../shared/i18n/locales/*.ts", { eager: true, import: "default" });

function labelOf(file: string): string {
  return file.replace(/^\.\.\//, "");
}

function localeOf(file: string): string {
  return file.slice(file.lastIndexOf("/") + 1, -".ts".length);
}

function ofBiz(file: string, messages: unknown): LocaleModule {
  const parts = file.split("/");
  const namespace = parts[parts.indexOf("i18n") + 1] ?? "";
  return { label: labelOf(file), namespace, locale: localeOf(file), messages: messages as Record<string, unknown> };
}

function ofShared(file: string, messages: unknown): LocaleModule {
  return {
    label: labelOf(file),
    namespace: "shared",
    locale: localeOf(file),
    messages: messages as Record<string, unknown>,
  };
}

export const localeModules: LocaleModule[] = [
  ...Object.entries(bizModules).map(([file, messages]) => ofBiz(file, messages)),
  ...Object.entries(sharedModules).map(([file, messages]) => ofShared(file, messages)),
];
