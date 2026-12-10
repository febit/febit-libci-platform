/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */

/**
 * The one palette for status semantics. Concrete hex: `tagColors` (oklch derivation) and Naive's button hover/pressed
 * computation parse colours in JS, and both reject `var(...)`.
 */
export const STATUS_COLORS = {
  success: "#10b981",
  warning: "#f59e0b",
  danger: "#e23b41",
  info: "#06b6d4",
  neutral: "#6b7280",
  queued: "#6366f1",
  manual: "#8b5cf6",
  canceling: "#f97316",
  canceled: "#f43f5e",
} as const;

/**
 * The same palette as CSS custom properties, for consumers that only ever paint it (inline style, `color-mix`) and
 * therefore want the light/dark variants from `tokens.css`.
 */
export const STATUS_COLOR_VARS = {
  success: "var(--libci-color-success)",
  warning: "var(--libci-color-warning)",
  danger: "var(--libci-color-danger)",
  info: "var(--libci-color-info)",
  neutral: "var(--libci-color-neutral)",
  queued: "var(--libci-color-queued)",
  manual: "var(--libci-color-manual)",
  canceling: "var(--libci-color-canceling)",
  canceled: "var(--libci-color-canceled)",
} as const;
