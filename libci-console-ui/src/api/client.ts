/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { AxiosInstance, AxiosRequestConfig, AxiosResponse } from "axios";
import axios from "axios";
import type { ApiEnvelope } from "@/shared/contract";
import { useGlobalLoadingBar } from "@/shared/composables/useGlobalLoadingBar";
import { apiBase, devkitEnabled } from "@/config/env";
import { markRequestEnd, markRequestStart } from "@/devkit/requestStats";
import { buildAuthHeaders } from "@/shared/auth/requestHeaders";
import { createAxiosInstance, setAxiosInstance } from "@/shared/http/client";
import {
  backendErrorMessage,
  errorDigest,
  fallbackCodeForStatus,
  headerRequestId,
  httpErrorMeta,
  isRetryableStatus,
  severityFromCode,
  severityFromCodeOr,
  toAppError,
} from "@/shared/http/error";
import i18n from "@/shared/i18n";
import { resolveErrorMessage } from "@/shared/i18n/errors";
import { logger } from "@/shared/utils/logger";
import { useAuthStore } from "@/stores/auth";
import { usePreferencesStore } from "@/stores/preferences";

interface TransportConfig extends AxiosRequestConfig {
  _rateRetried?: boolean;
  _statsStart?: number;
  _sentWithAuth?: boolean;
}

export const http: AxiosInstance = createAxiosInstance({ baseURL: apiBase });

setAxiosInstance(http);

const DEFAULT_RATE_RETRY_MS = 1_000;
const MAX_RATE_RETRY_MS = 30_000;
// Upstream delegate credentials map to 401 too; they must not be mistaken for a platform session expiry.
const DELEGATE_TOKEN_ERROR_CODES = new Set(["GITLAB_TOKEN_INVALID", "GITEA_TOKEN_INVALID"]);

/** Accepts delta-seconds or an HTTP-date; clamped so a bogus far-future header cannot park a request for hours. `null` means no usable delay. */
export function parseRetryAfterMs(value: unknown, now: number = Date.now()): number | null {
  const raw = Array.isArray(value) ? value[0] : value;
  if (typeof raw !== "string" || raw.trim() === "") {
    return null;
  }
  const seconds = Number(raw);
  if (Number.isFinite(seconds) && seconds > 0) {
    return Math.min(seconds * 1000, MAX_RATE_RETRY_MS);
  }
  const at = Date.parse(raw);
  if (!Number.isFinite(at)) {
    return null;
  }
  const wait = at - now;
  return wait > 0 ? Math.min(wait, MAX_RATE_RETRY_MS) : null;
}

export { buildAuthHeaders } from "@/shared/auth/requestHeaders";

function installRequestContext(): void {
  http.interceptors.request.use(config => {
    const headers = buildAuthHeaders();
    if (headers.Authorization) {
      config.headers.Authorization = headers.Authorization;
    } else {
      // A retried config may still carry the previous (now cleared) token.
      delete config.headers.Authorization;
    }
    // Must be recorded per request: on concurrent 401s the rest would look like failed auth.
    (config as TransportConfig)._sentWithAuth = headers.Authorization != null;
    return config;
  });

  // The locale must not be cached at module load: it can change mid-session.
  http.interceptors.request.use(config => {
    config.headers["Accept-Language"] = usePreferencesStore().locale;
    return config;
  });
}

function installDevkitStats(): void {
  http.interceptors.request.use(config => {
    (config as TransportConfig)._statsStart = Date.now();
    markRequestStart();
    return config;
  });
  http.interceptors.response.use(
    (resp: AxiosResponse<ApiEnvelope<unknown>>) => {
      const cfg = resp.config as TransportConfig;
      markRequestEnd({
        method: (cfg.method ?? "get").toUpperCase(),
        url: cfg.url ?? "",
        status: resp.status,
        ok: resp.data?.success !== false,
        canceled: false,
        du: cfg._statsStart != null ? Date.now() - cfg._statsStart : 0,
      });
      return resp;
    },
    error => {
      const cfg = (error?.config ?? {}) as TransportConfig;
      const canceled = axios.isCancel(error) || error?.code === "ERR_CANCELED";
      markRequestEnd({
        method: (cfg.method ?? "get").toUpperCase(),
        url: cfg.url ?? "",
        status: error?.response?.status ?? 0,
        ok: false,
        canceled,
        du: cfg._statsStart != null ? Date.now() - cfg._statsStart : 0,
      });
      throw error;
    },
  );
}

/** Only drops the session: navigation belongs to the router (a hard redirect here would reload the SPA). */
export function signOut(): void {
  useAuthStore().logout();
}

let loadingCount = 0;

function startLoadingBar(): void {
  loadingCount += 1;
  if (loadingCount === 1) {
    useGlobalLoadingBar().start();
  }
}

function finishLoadingBar(): void {
  loadingCount = Math.max(0, loadingCount - 1);
  if (loadingCount === 0) {
    useGlobalLoadingBar().finish();
  }
}

function errorLoadingBar(): void {
  loadingCount = Math.max(0, loadingCount - 1);
  if (loadingCount === 0) {
    useGlobalLoadingBar().error();
  }
}

function installLoadingBarFeedback(): void {
  http.interceptors.request.use(config => {
    startLoadingBar();
    return config;
  });

  http.interceptors.response.use(
    resp => {
      finishLoadingBar();
      return resp;
    },
    error => {
      if (axios.isCancel(error) || error?.code === "ERR_CANCELED") {
        finishLoadingBar();
      } else {
        errorLoadingBar();
      }
      return Promise.reject(error);
    },
  );
}

function delay(ms: number): Promise<void> {
  return new Promise(resolve => setTimeout(resolve, ms));
}

function installResponseContract(): void {
  http.interceptors.response.use(
    (resp: AxiosResponse<ApiEnvelope<unknown>>) => {
      const body = resp.data;
      if (!body.success) {
        throw toAppError(
          body.code,
          body.message,
          "business",
          severityFromCode(body.code),
          undefined,
          undefined,
          headerRequestId(resp.headers),
        );
      }
      return resp;
    },
    async error => {
      if (axios.isCancel(error) || error?.code === "ERR_CANCELED") {
        throw toAppError("CANCELED", "Request canceled", "transport", "info");
      }

      const config = (error?.config ?? {}) as TransportConfig;
      const status: number = error?.response?.status ?? 0;
      const body = error?.response?.data as ErrorBody | undefined;
      const fallbackCode = fallbackCodeForStatus(status);
      const code: string = body?.code || fallbackCode;
      const requestId = headerRequestId(error?.response?.headers);

      if (
        (status === 401 || code === "AUTH_EXPIRED")
        && (config._sentWithAuth !== true || DELEGATE_TOKEN_ERROR_CODES.has(code))
      ) {
        // A 401 without a platform token, or from an upstream credential, is failed auth — not an expired session.
        logger.warn("http", "Authentication failed", { status, code, url: config.url }, errorDigest(error));
        throw toAppError(
          code,
          resolveErrorMessage(code, bodyErrorMessage(body, status)),
          "transport",
          "warn",
          status,
          false,
          requestId,
          error,
        );
      }

      if (status === 401 || code === "AUTH_EXPIRED") {
        logger.warn("http", "Session rejected, clearing sign-in state", { status, code }, errorDigest(error));
        signOut();
        throw toAppError(
          code,
          i18n.global.t("error.AUTH_EXPIRED"),
          "transport",
          "critical",
          401,
          undefined,
          undefined,
          error,
        );
      }

      if ((status === 429 || code === "RATE_LIMITED") && !config._rateRetried) {
        const retryAfter = error?.response?.headers?.["retry-after"];
        const waitMs = parseRetryAfterMs(retryAfter) ?? DEFAULT_RATE_RETRY_MS;
        logger.warn(
          "http",
          "Rate limited, scheduling a retry",
          { url: config.url, status, retryAfter, waitMs },
          errorDigest(error),
        );
        await delay(waitMs);
        return http.request({ ...config, _rateRetried: true } as TransportConfig);
      }

      if (!error?.response) {
        logger.error(
          "http",
          "Network error, request never reached the server",
          { code: (error as { code?: string })?.code },
          errorDigest(error),
        );
        throw toAppError(
          "NETWORK_ERROR",
          networkErrorMessage(),
          "transport",
          "error",
          undefined,
          true,
          undefined,
          error,
        );
      }

      const meta = httpErrorMeta(status);
      // A known server code (e.g. 409 + INFO) may be milder than the status's default severity.
      const severity = severityFromCodeOr(code, meta.severity);
      if (severity === "error" || severity === "critical") {
        logger.error("http", "HTTP request failed", { status, code, url: config.url }, errorDigest(error));
      }
      const retryable = isRetryableStatus(status);
      const message = bodyErrorMessage(body, status);
      throw toAppError(code, message, meta.domain, severity, status, retryable, requestId, error);
    },
  );
}

function networkErrorMessage(): string {
  return i18n.global.t("error.NETWORK_ERROR");
}

interface ErrorBody {
  code?: string;
  message?: string;
  error?: string;
}

/** Never localized here: server copy passes through, localization belongs to the presentation layer. */
function bodyErrorMessage(body: ErrorBody | undefined, status: number): string {
  return backendErrorMessage({ data: body } as AxiosResponse) ?? fallbackMessage(status);
}

function fallbackMessage(status: number): string {
  const key = status >= 500 ? "error.HTTP_SERVER_ERROR" : "error.HTTP_CLIENT_ERROR";
  return i18n.global.t(key);
}

// Request interceptors run LIFO and response interceptors FIFO: this registration order is the execution contract.
installRequestContext();
if (devkitEnabled) {
  installDevkitStats();
}
installLoadingBarFeedback();
installResponseContract();
