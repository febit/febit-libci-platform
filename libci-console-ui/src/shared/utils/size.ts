/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
const BYTE_UNITS = ["B", "KB", "MB", "GB", "TB"] as const;

export function formatBytes(bytes: number | null | undefined): string {
  if (bytes == null || bytes < 0) {
    return "—";
  }
  if (bytes === 0) {
    return "0 B";
  }
  let value = bytes;
  let i = 0;
  while (value >= 1024 && i < BYTE_UNITS.length - 1) {
    value /= 1024;
    i++;
  }
  let rounded = Number(value >= 10 ? value.toFixed(0) : value.toFixed(1));
  // Rounding can reach the next unit (1048575 B → "1024 KB"): promote instead of printing 1024 KB.
  if (rounded >= 1024 && i < BYTE_UNITS.length - 1) {
    rounded /= 1024;
    i++;
  }
  const text = rounded >= 10 ? rounded.toFixed(0) : rounded.toFixed(1);
  return `${text.replace(/\.0$/, "")} ${BYTE_UNITS[i]}`;
}
