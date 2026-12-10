/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { createI18n } from "vue-i18n";

import enUS from "./locales/en-US";
import zhCN from "./locales/zh-CN";

export const SUPPORTED_LOCALES = ["zh-CN", "en-US"] as const;
export type SupportedLocale = (typeof SUPPORTED_LOCALES)[number];

const i18n = createI18n({
  legacy: false,
  locale: "zh-CN",
  fallbackLocale: "zh-CN",
  messages: {
    "zh-CN": zhCN,
    "en-US": enUS,
  },
  missingWarn: false,
  fallbackWarn: false,
});

export default i18n;

/** Must mirror onto `<html lang>`: screen readers pick pronunciation from it, and `index.html` ships only the default. */
export function applyLocale(locale: SupportedLocale): void {
  i18n.global.locale.value = locale;
  document.documentElement.lang = locale;
}

/** Contract: deep-merged per namespace, so business keys may override shared ones. */
export function registerMessages(locale: SupportedLocale, messages: Record<string, unknown>): void {
  i18n.global.mergeLocaleMessage(locale, messages);
}
