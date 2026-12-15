/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { AxiosResponse } from "axios";
import axios from "axios";
import { describe, expect, it } from "vitest";
import {
  httpErrorMeta,
  isRetryableStatus,
  normalizeError,
  toAppError,
  unwrap,
  withRetryAction,
} from "@/shared/http/error";
import { asAppError } from "@/test-utils/app-error";
// Registers the business error namespace so codes like error.CLIENT_ERROR resolve.
import "@/i18n";

function asAxiosError(init: { status?: number; data?: unknown; headers?: Record<string, string> }): Error {
  const e = new Error("Request failed") as Error & { isAxiosError: boolean; response?: AxiosResponse };
  e.isAxiosError = true;
  if (init.status != null) {
    e.response = {
      status: init.status,
      data: init.data ?? {},
      headers: (init.headers ?? {}) as AxiosResponse["headers"],
    } as unknown as AxiosResponse;
  }
  return e;
}

function envResp(success: boolean, data: unknown, code = "", message = ""): AxiosResponse {
  return {
    data: { success, data, code, message },
    headers: {},
    config: {},
    status: 200,
    statusText: "",
  } as unknown as AxiosResponse;
}

describe("normalizeError (request cancellation)", () => {
  it("axios cancel -> CANCELED + inline, not a retryable network error", () => {
    const err = normalizeError(new axios.CanceledError("canceled"));
    expect(err.code).toBe("CANCELED");
    expect(err.channel).toBe("inline");
    expect(err.retryable).toBeUndefined();
  });
});

describe("httpErrorMeta (HTTP status -> error metadata)", () => {
  it("known statuses use exact definitions", () => {
    expect(httpErrorMeta(401)).toEqual({ domain: "transport", severity: "critical" });
    expect(httpErrorMeta(403)).toEqual({ domain: "permission", severity: "warn" });
    expect(httpErrorMeta(404)).toEqual({ domain: "business", severity: "error" });
    expect(httpErrorMeta(405)).toEqual({ domain: "business", severity: "error" });
    expect(httpErrorMeta(408)).toEqual({ domain: "transport", severity: "error" });
    expect(httpErrorMeta(422)).toEqual({ domain: "validation", severity: "warn" });
  });

  it("4xx fallback: business / error", () => {
    expect(httpErrorMeta(400)).toEqual({ domain: "business", severity: "error" });
    expect(httpErrorMeta(418)).toEqual({ domain: "business", severity: "error" });
  });

  it("5xx fallback: transport / critical", () => {
    expect(httpErrorMeta(500)).toEqual({ domain: "transport", severity: "critical" });
    expect(httpErrorMeta(503)).toEqual({ domain: "transport", severity: "critical" });
  });

  it("others (2xx etc.) fallback: transport / error", () => {
    expect(httpErrorMeta(200)).toEqual({ domain: "transport", severity: "error" });
  });
});

describe("toAppError (builds AppError)", () => {
  it("assembles all fields", () => {
    expect(toAppError("CODE", "消息", "business", "warn", 400, false)).toEqual({
      code: "CODE",
      message: "消息",
      domain: "business",
      severity: "warn",
      httpStatus: 400,
      retryable: false,
    });
  });

  it("omits httpStatus / retryable when missing", () => {
    const err = toAppError("CODE", "消息", "transport", "error");
    expect(err).toMatchObject({
      code: "CODE",
      message: "消息",
      domain: "transport",
      severity: "error",
    });
    expect(err.httpStatus).toBeUndefined();
    expect(err.retryable).toBeUndefined();
  });
});

describe("unwrap (envelope -> business data)", () => {
  it("success envelope -> returns data", () => {
    expect(unwrap(envResp(true, { id: 1 }))).toEqual({ id: 1 });
  });

  it("failure envelope -> throws business AppError", () => {
    expect(() => unwrap(envResp(false, null, "E_1", "操作失败"))).toThrowError(/操作失败/);
  });
});

describe("normalizeError (arbitrary exception -> AppError)", () => {
  it("object with code returned as-is", () => {
    const e = asAppError({ code: "X", message: "m" });
    expect(normalizeError(e)).toBe(e);
  });

  it("error instance -> code=CLIENT_ERROR, message=error text", () => {
    const err = normalizeError(new Error("炸了"));
    expect(err.code).toBe("CLIENT_ERROR");
    expect(err.message).toBe("炸了");
    expect(err.domain).toBe("business");
    expect(err.severity).toBe("error");
    expect(err.channel).toBe("notify");
  });

  it("plain string -> stringified as message", () => {
    expect(normalizeError("boom").code).toBe("CLIENT_ERROR");
    expect(normalizeError("boom").message).toBe("boom");
  });

  it("empty string -> fallback text (only when raw empty)", () => {
    expect(normalizeError("").message).toBe("客户端处理失败，请重试");
  });
});

describe("normalizeError (axios HTTP error)", () => {
  it("no response (network down / timeout) -> NETWORK_ERROR / transport / notify / retryable", () => {
    const err = normalizeError(asAxiosError({}));
    expect(err.code).toBe("NETWORK_ERROR");
    expect(err.domain).toBe("transport");
    expect(err.severity).toBe("error");
    expect(err.channel).toBe("notify");
    expect(err.retryable).toBe(true);
    expect(err.httpStatus).toBeUndefined();
  });

  it("5xx -> HTTP_SERVER_ERROR / transport / critical, retryable shares set with interceptor", () => {
    const err = normalizeError(
      asAxiosError({ status: 500, data: { error: "Internal Server Error" }, headers: { "x-request-id": "r1" } }),
    );
    expect(axios.isAxiosError(err)).toBe(false);
    expect(err.code).toBe("HTTP_SERVER_ERROR");
    expect(err.domain).toBe("transport");
    expect(err.severity).toBe("critical");
    expect(err.channel).toBe("notify");
    expect(err.httpStatus).toBe(500);
    expect(err.retryable).toBe(isRetryableStatus(500));
    expect(err.retryable).toBe(false);
    expect(err.requestId).toBe("r1");
    expect(err.message).toBe("Internal Server Error");
    expect(isRetryableStatus(502)).toBe(true);
    expect(isRetryableStatus(408)).toBe(true);
  });

  it("4xx fallback -> HTTP_CLIENT_ERROR / business / notify (not 403/422)", () => {
    const err = normalizeError(asAxiosError({ status: 400, data: {} }));
    expect(err.code).toBe("HTTP_CLIENT_ERROR");
    expect(err.domain).toBe("business");
    expect(err.channel).toBe("notify");
    expect(err.retryable).toBe(false);
  });

  it("403 → permission / modal", () => {
    const err = normalizeError(asAxiosError({ status: 403, data: {} }));
    expect(err.domain).toBe("permission");
    expect(err.channel).toBe("modal");
  });

  it("422 → validation / inline", () => {
    const err = normalizeError(asAxiosError({ status: 422, data: {} }));
    expect(err.domain).toBe("validation");
    expect(err.channel).toBe("inline");
  });

  it("valid AppError (non-axios) returned as-is, no re-wrap", () => {
    const e = asAppError({ code: "X", message: "m" });
    expect(normalizeError(e)).toBe(e);
  });
});

describe("shared/http/error withRetryAction", () => {
  const retry = () => {};

  it("transport failure (incl. 500) -> adds onRetry without changing retryable", () => {
    for (const err of [
      asAppError({ code: "HTTP_SERVER_ERROR", message: "m", domain: "transport", retryable: false }),
      asAppError({ code: "NETWORK_ERROR", message: "m", domain: "transport", retryable: true }),
    ]) {
      const out = withRetryAction(err, retry);
      expect(out.onRetry).toBe(retry);
      expect(out.retryable).toBe(err.retryable);
    }
  });

  it("terminal failures give no retry entry (session expired / auth failed / canceled)", () => {
    for (const code of ["AUTH_EXPIRED", "UNAUTHORIZED", "CANCELED"]) {
      const err = asAppError({ code, message: "m", domain: "transport", retryable: false });
      expect(withRetryAction(err, retry).onRetry, code).toBeUndefined();
    }
  });

  it("non-transport failures unchanged", () => {
    const err = asAppError({ code: "BOOM", message: "m", domain: "business" });
    expect(withRetryAction(err, retry)).toBe(err);
  });
});
