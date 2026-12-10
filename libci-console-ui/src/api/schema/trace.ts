/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { TraceLine } from "@/shared/trace/types";

export interface TracePage {
  lines: TraceLine[];
  startLine: number;
  nextAfter: number;
  nextBefore?: number | null;
  totalLines: number;
  truncated: boolean;
  lastLineComplete: boolean;
  finished: boolean;
}
