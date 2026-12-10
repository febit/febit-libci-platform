/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { Component } from "vue";
import { STATUS_COLORS } from "@/shared/utils/statusColors";

export type EnumTone = "default" | "primary" | "info" | "success" | "warning" | "error";

export const TONE_COLORS: Record<EnumTone, string> = {
  default: STATUS_COLORS.neutral,
  primary: "#2f6af0",
  info: STATUS_COLORS.info,
  success: STATUS_COLORS.success,
  warning: STATUS_COLORS.warning,
  error: STATUS_COLORS.danger,
};

export type BooleanKey = "T" | "F";

export type EnumValue = string | number | boolean;

export interface EnumItem {
  label: () => string;
  value?: EnumValue;
  asTag?: boolean;
  theme?: EnumTone;
  color?: string;
  icon?: Component;
  iconColor?: string;
}

export interface EnumItemWithIcon extends EnumItem {
  icon: Component;
  iconColor: string;
}

/**
 * Resolves an enum value to its display label. A missing entry falls back to the raw value: returning `enum.x.y`
 * would leak the i18n key, and the key audit only inspects static literals, so it cannot catch this path.
 */
export function enumLabel(options: Record<string, EnumItem>, value: string | null | undefined, fallback = ""): string {
  if (!value) {
    return fallback;
  }
  return options[value]?.label?.() ?? value;
}

/**
 * Resolves a wire value to its option key: direct key first, then loose string match on `value`.
 * Numeric and string forms of the same value resolve alike; callers fall back to the raw value on null.
 */
export function enumKeyOf(options: Record<string, EnumItem>, value: unknown): string | null {
  if (value == null) {
    return null;
  }
  const raw = String(value);
  if (options[raw]) {
    return raw;
  }
  for (const [key, def] of Object.entries(options)) {
    if (def.value !== undefined && String(def.value) === raw) {
      return key;
    }
  }
  return null;
}
