/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { AxiosResponse } from "axios";
import axios from "axios";
import type { ApiEnvelope, AppError, Channel, ErrorDomain, Severity } from "@/shared/contract";
import { ERROR_META } from "@/shared/generated/errorMeta";
import i18n from "@/shared/i18n";

// Axios errors carry config.headers.Authorization: only scalar diagnostics may be logged or kept as cause.
export function errorDigest(error: unknown): Record<string, unknown> {
  if (error == null || typeof error !== "object") {
    return { message: String(error) };
  }
  const e = error as {
    name?: unknown;
    message?: unknown;
    code?: unknown;
    stack?: unknown;
    config?: { url?: unknown };
    response?: { status?: unknown };
  };
  return {
    name: e.name ?? null,
    message: e.message ?? null,
    code: e.code ?? null,
    status: e.response?.status ?? null,
    url: e.config?.url ?? null,
    stack: typeof e.stack === "string" ? e.stack : null,
  };
}

export function toAppError(
  code: string,
  message: string,
  domain: ErrorDomain,
  severity: Severity,
  httpStatus?: number,
  retryable?: boolean,
  requestId?: string,
  cause?: unknown,
): AppError {
  return {
    code,
    message,
    domain,
    severity,
    httpStatus,
    retryable,
    ...(requestId ? { requestId } : {}),
    ...(cause === undefined ? {} : { cause: errorDigest(cause) }),
  };
}

/** Header keys are lowercased. */
export function headerRequestId(headers: unknown): string | undefined {
  if (!headers || typeof headers !== "object") {
    return undefined;
  }
  const value = (headers as Record<string, unknown>)["x-request-id"];
  return typeof value === "string" && value ? value : undefined;
}

const HTTP_ERROR_META: Partial<Record<number, { domain: ErrorDomain; severity: Severity }>> = {
  401: { domain: "transport", severity: "critical" },
  403: { domain: "permission", severity: "warn" },
  404: { domain: "business", severity: "error" },
  405: { domain: "business", severity: "error" },
  408: { domain: "transport", severity: "error" },
  422: { domain: "validation", severity: "warn" },
};

export function httpErrorMeta(status: number): { domain: ErrorDomain; severity: Severity } {
  const known = HTTP_ERROR_META[status];
  if (known) {
    return known;
  }
  if (status >= 400 && status < 500) {
    return { domain: "business", severity: "error" };
  }
  if (status >= 500) {
    return { domain: "transport", severity: "critical" };
  }
  return { domain: "transport", severity: "error" };
}

// The backend level describes how severe the condition is; DEBUG/INFO must not surface as a red error toast.
const LEVEL_SEVERITY: Record<"DEBUG" | "INFO" | "WARN" | "ERROR", Severity> = {
  DEBUG: "info",
  INFO: "info",
  WARN: "warn",
  ERROR: "error",
};

export function severityFromCode(code: string): Severity {
  return severityFromCodeOr(code, "error");
}

/** Known server codes carry their own level; status-derived codes fall back to the HTTP status mapping. */
export function severityFromCodeOr(code: string, fallback: Severity): Severity {
  const level = ERROR_META[code]?.level;
  return level ? LEVEL_SEVERITY[level] : fallback;
}

export function unwrap<T>(resp: AxiosResponse<ApiEnvelope<T>>): T {
  const env = resp.data;
  if (!env.success) {
    throw toAppError(
      env.code,
      env.message,
      "business",
      severityFromCode(env.code),
      undefined,
      undefined,
      headerRequestId(resp.headers),
    );
  }
  return env.data;
}

function httpErrorChannel(status: number): Channel {
  if (status === 403) {
    return "modal";
  }
  if (status === 422) {
    return "inline";
  }
  return "notify";
}

export function backendErrorMessage(resp: AxiosResponse | undefined): string | undefined {
  const data = resp?.data as { error?: unknown; message?: unknown } | undefined;
  if (typeof data?.error === "string" && data.error) {
    return data.error;
  }
  if (typeof data?.message === "string" && data.message) {
    return data.message;
  }
  return undefined;
}

export function fallbackCodeForStatus(status: number): AppError["code"] {
  return status >= 500 ? "HTTP_SERVER_ERROR" : "HTTP_CLIENT_ERROR";
}

const RETRYABLE_STATUSES: ReadonlySet<number> = new Set([408, 502, 503, 504]);

export function isRetryableStatus(status: number): boolean {
  return RETRYABLE_STATUSES.has(status);
}

function codeForStatus(status: number): AppError["code"] {
  if (status >= 400) {
    return fallbackCodeForStatus(status);
  }
  return "HTTP_ERROR";
}

export function normalizeError(e: unknown): AppError {
  // A cancellation is control flow, not a failure: reporting it as a retryable network error would toast on every
  // tab switch and defeat `source.ts`'s CANCELED branch (which can never see it otherwise).
  if (axios.isCancel(e)) {
    return {
      code: "CANCELED",
      message: "",
      domain: "transport",
      severity: "info",
      channel: "inline",
      cause: errorDigest(e),
    };
  }
  // Must come first: an AxiosError also has `code`, so the AppError branch would swallow it.
  if (axios.isAxiosError(e)) {
    const status = e.response?.status;
    const reqId = headerRequestId(e.response?.headers);
    const extra = reqId ? { requestId: reqId } : {};
    if (status != null) {
      const meta = httpErrorMeta(status);
      const code = codeForStatus(status);
      const message = backendErrorMessage(e.response) ?? i18n.global.t(`error.${code}`);
      return {
        code,
        message,
        domain: meta.domain,
        severity: meta.severity,
        channel: httpErrorChannel(status),
        httpStatus: status,
        retryable: isRetryableStatus(status),
        cause: errorDigest(e),
        ...extra,
      } satisfies AppError;
    }
    return {
      code: "NETWORK_ERROR",
      message: i18n.global.t("error.NETWORK_ERROR"),
      domain: "transport",
      severity: "error",
      channel: "notify",
      retryable: true,
      cause: errorDigest(e),
      ...extra,
    } satisfies AppError;
  }
  // Returned as-is: a second wrap would drop fields.
  if (e && typeof e === "object" && "code" in (e as Record<string, unknown>)) {
    return e as AppError;
  }
  const raw = e instanceof Error ? e.message : String(e);
  return {
    code: "CLIENT_ERROR",
    message: raw || i18n.global.t("error.CLIENT_ERROR"),
    domain: "business",
    severity: "error",
    channel: "notify",
    cause: errorDigest(e),
  } satisfies AppError;
}

/** Terminal failures: these codes must never offer a "retry" action. */
const NON_RETRYABLE_CODES: ReadonlySet<string> = new Set(["AUTH_EXPIRED", "UNAUTHORIZED", "CANCELED"]);

/** Applies to any transport failure but the terminal ones, while `retryable` stays narrow; must not rewrite the transport's own verdict. */
export function withRetryAction(err: AppError, onRetry: () => void): AppError {
  if (err.domain !== "transport" || NON_RETRYABLE_CODES.has(err.code)) {
    return err;
  }
  return { ...err, onRetry };
}

/** The technical detail rides along as `cause`, so it still reaches logs and error reports. */
export function missingContextError(detail: string): AppError {
  return toAppError(
    "CLIENT_ERROR",
    i18n.global.t("error.CLIENT_ERROR"),
    "business",
    "error",
    undefined,
    undefined,
    undefined,
    new Error(detail),
  );
}

export function projectNotLoadedError(): AppError {
  return toAppError("PROJECT_NOT_LOADED", i18n.global.t("error.PROJECT_NOT_LOADED"), "business", "warn");
}
