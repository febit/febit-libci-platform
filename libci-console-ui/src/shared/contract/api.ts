/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
export interface ApiEnvelope<T> {
  readonly success: boolean;
  readonly code: string;
  readonly timestamp: string;
  readonly message: string;
  readonly data: T;
}

export type ErrorDomain = "transport" | "business" | "permission" | "validation";
export type Severity = "critical" | "error" | "warn" | "info";
export type Channel = "message" | "notify" | "inline" | "modal";

export interface ApiError {
  readonly code: string;
  readonly message: string;
  readonly httpStatus?: number;
}

export interface AppError extends ApiError {
  readonly domain: ErrorDomain;
  readonly severity?: Severity;
  readonly channel?: Channel;
  readonly fieldErrors?: Record<string, string>;
  readonly retryable?: boolean;
  readonly onRetry?: () => void;
  /** Contract: response header X-Request-ID. */
  readonly requestId?: string;
  readonly cause?: unknown;
}

export interface Pageable {
  page: number;
  size: number;
  sort?: string[];
  order?: "asc" | "desc";
}

export interface Page<T> {
  rows: T[];
  meta: {
    page: number;
    size: number;
    total: number;
  };
}

export function pageToQuery(page?: Pageable): Record<string, unknown> {
  if (!page) {
    return {};
  }
  const q: Record<string, unknown> = { page: page.page, size: page.size };
  if (page.order) {
    q.order = page.order;
  }
  if (page.sort?.length) {
    // The backend accepts repeated `sort` params (PaginationArgumentResolver); keep every column.
    q.sort = [...page.sort];
  }
  return q;
}
