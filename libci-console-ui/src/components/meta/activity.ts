/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { ProjectActivityVO } from "@/api/schema";
import { enumLabel, ENUMS } from "@/components/meta/enums";

export function verbOf(row: ProjectActivityVO): string {
  return enumLabel(ENUMS.activityType, row.type, row.type ?? "");
}

export function severityGutterStyle(severity: string | null | undefined): Record<string, string> {
  const item = severity
    ? ENUMS.operationSeverity[severity as keyof typeof ENUMS.operationSeverity]
    : ENUMS.operationSeverity.NORMAL;
  return { background: item?.color ?? ENUMS.operationSeverity.NORMAL.color ?? "" };
}
