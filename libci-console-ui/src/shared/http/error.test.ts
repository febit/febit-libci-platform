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

describe("normalizeError（请求取消）", () => {
  it("axios 取消 → CANCELED + inline，不报告为可重试网络错误", () => {
    const err = normalizeError(new axios.CanceledError("canceled"));
    expect(err.code).toBe("CANCELED");
    expect(err.channel).toBe("inline");
    expect(err.retryable).toBeUndefined();
  });
});

describe("httpErrorMeta（HTTP 状态 → error 元数据）", () => {
  it("已知状态走精确定义", () => {
    expect(httpErrorMeta(401)).toEqual({ domain: "transport", severity: "critical" });
    expect(httpErrorMeta(403)).toEqual({ domain: "permission", severity: "warn" });
    expect(httpErrorMeta(404)).toEqual({ domain: "business", severity: "error" });
    expect(httpErrorMeta(405)).toEqual({ domain: "business", severity: "error" });
    expect(httpErrorMeta(408)).toEqual({ domain: "transport", severity: "error" });
    expect(httpErrorMeta(422)).toEqual({ domain: "validation", severity: "warn" });
  });

  it("4xx 兜底：business / error", () => {
    expect(httpErrorMeta(400)).toEqual({ domain: "business", severity: "error" });
    expect(httpErrorMeta(418)).toEqual({ domain: "business", severity: "error" });
  });

  it("5xx 兜底：transport / critical", () => {
    expect(httpErrorMeta(500)).toEqual({ domain: "transport", severity: "critical" });
    expect(httpErrorMeta(503)).toEqual({ domain: "transport", severity: "critical" });
  });

  it("其他（2xx 等）兜底：transport / error", () => {
    expect(httpErrorMeta(200)).toEqual({ domain: "transport", severity: "error" });
  });
});

describe("toAppError（组装 AppError）", () => {
  it("完整字段组装", () => {
    expect(toAppError("CODE", "消息", "business", "warn", 400, false)).toEqual({
      code: "CODE",
      message: "消息",
      domain: "business",
      severity: "warn",
      httpStatus: 400,
      retryable: false,
    });
  });

  it("可选字段缺省时省略 httpStatus / retryable", () => {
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

describe("unwrap（信封 → 业务数据）", () => {
  it("success 信封 → 返回 data", () => {
    expect(unwrap(envResp(true, { id: 1 }))).toEqual({ id: 1 });
  });

  it("失败信封 → 抛出业务 AppError", () => {
    expect(() => unwrap(envResp(false, null, "E_1", "操作失败"))).toThrowError(/操作失败/);
  });
});

describe("normalizeError（任意异常 → AppError）", () => {
  it("已是带 code 的对象 → 原样返回", () => {
    const e = asAppError({ code: "X", message: "m" });
    expect(normalizeError(e)).toBe(e);
  });

  it("error 实例 → code=CLIENT_ERROR，message=错误文案", () => {
    const err = normalizeError(new Error("炸了"));
    expect(err.code).toBe("CLIENT_ERROR");
    expect(err.message).toBe("炸了");
    expect(err.domain).toBe("business");
    expect(err.severity).toBe("error");
    expect(err.channel).toBe("notify");
  });

  it("普通字符串 → String 化作为 message", () => {
    expect(normalizeError("boom").code).toBe("CLIENT_ERROR");
    expect(normalizeError("boom").message).toBe("boom");
  });

  it("空字符串 → 兜底文案（仅 raw 为空时触发）", () => {
    expect(normalizeError("").message).toBe("客户端处理失败，请重试");
  });
});

describe("normalizeError（axios HTTP 错误）", () => {
  it("无响应（网络中断 / 超时）→ NETWORK_ERROR / transport / notify / 可重试", () => {
    const err = normalizeError(asAxiosError({}));
    expect(err.code).toBe("NETWORK_ERROR");
    expect(err.domain).toBe("transport");
    expect(err.severity).toBe("error");
    expect(err.channel).toBe("notify");
    expect(err.retryable).toBe(true);
    expect(err.httpStatus).toBeUndefined();
  });

  it("5xx → HTTP_SERVER_ERROR / transport / critical，retryable 与拦截器共用同一集合", () => {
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

  it("4xx 兜底 → HTTP_CLIENT_ERROR / business / notify（非 403/422）", () => {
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

  it("已是合规 AppError（非 axios）→ 原样返回，不二次包装", () => {
    const e = asAppError({ code: "X", message: "m" });
    expect(normalizeError(e)).toBe(e);
  });
});

describe("shared/http/error withRetryAction", () => {
  const retry = () => {};

  it("传输层失败（含 500）→ 附加 onRetry，但不改写 retryable", () => {
    for (const err of [
      asAppError({ code: "HTTP_SERVER_ERROR", message: "m", domain: "transport", retryable: false }),
      asAppError({ code: "NETWORK_ERROR", message: "m", domain: "transport", retryable: true }),
    ]) {
      const out = withRetryAction(err, retry);
      expect(out.onRetry).toBe(retry);
      expect(out.retryable).toBe(err.retryable);
    }
  });

  it("终态失败不给重试入口（会话失效 / 认证失败 / 已取消）", () => {
    for (const code of ["AUTH_EXPIRED", "UNAUTHORIZED", "CANCELED"]) {
      const err = asAppError({ code, message: "m", domain: "transport", retryable: false });
      expect(withRetryAction(err, retry).onRetry, code).toBeUndefined();
    }
  });

  it("非传输层失败不改动", () => {
    const err = asAppError({ code: "BOOM", message: "m", domain: "business" });
    expect(withRetryAction(err, retry)).toBe(err);
  });
});
