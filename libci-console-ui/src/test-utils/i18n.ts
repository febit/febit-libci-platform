/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
interface SharedI18nOptions {
  t?: (key: string) => string;
  te?: (key: string) => boolean;
}

export function mockSharedI18n(options: SharedI18nOptions = {}): {
  SUPPORTED_LOCALES: readonly string[];
  default: { global: { t: (key: string) => string; te: (key: string) => boolean } };
  registerMessages: (locale: string, messages: unknown) => void;
  applyLocale: (locale: string) => void;
} {
  const t = options.t ?? ((key: string) => `T:${key}`);
  const te = options.te ?? (() => true);
  return {
    SUPPORTED_LOCALES: ["zh-CN", "en-US"],
    default: { global: { t, te } },
    registerMessages: () => {},
    applyLocale: () => {},
  };
}
