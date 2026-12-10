/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
/** Contract: serialized as UPPER_SNAKE enum constant names (IEnumNameValued) — never lowercase them. */
export type SystemInfoSensitivity = "PUBLIC" | "INTERNAL" | "RESTRICTED";

/** Contract: PERCENT is 0..100, BYTES a byte count, DURATION milliseconds, DATETIME ISO-8601, LIST line-per-entry. */
export type SystemInfoValueType =
  | "STRING"
  | "NUMBER"
  | "PERCENT"
  | "BOOLEAN"
  | "URL"
  | "SECRET"
  | "DURATION"
  | "BYTES"
  | "DATETIME"
  | "MULTILINE"
  | "LIST";

export type SystemInfoConnectivityStatus = "OK" | "DEGRADED" | "UNREACHABLE";

export interface SystemInfoConnectivityVO {
  status: SystemInfoConnectivityStatus;
  latencyMs: number | null;
}

export interface SystemInfoItemVO {
  key: string;
  value: string | null;
  valueType: SystemInfoValueType;
  /** Matched the sensitivity check: the value is stripped server-side and no endpoint reveals it. */
  sensitive: boolean;
  /** A sensitive key still exists, with a null value. */
  present: boolean;
  source: string;
}

export interface SystemInfoCategoryVO {
  key: string;
  title: string;
  sensitivity: SystemInfoSensitivity;
  connectivity: SystemInfoConnectivityVO | null;
  items: SystemInfoItemVO[];
}

export interface SystemInfoVO {
  categories: SystemInfoCategoryVO[];
}
