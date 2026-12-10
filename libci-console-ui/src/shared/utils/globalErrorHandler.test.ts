/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { MockInstance } from "vitest";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import {
  installGlobalErrorHandlers,
  rejectionHandler,
  vueErrorHandler,
  windowErrorHandler,
} from "@/shared/utils/globalErrorHandler";

describe("globalErrorHandler", () => {
  let error: MockInstance;

  beforeEach(() => {
    error = vi.spyOn(console, "error").mockImplementation(() => {});
  });

  afterEach(() => {
    vi.restoreAllMocks();
  });

  it("vueErrorHandler 带组件 info 与脱敏摘要", () => {
    vueErrorHandler(new Error("boom"), undefined, "render function");
    expect(error).toHaveBeenCalledWith(
      "[vue]",
      "Component error: render function",
      expect.objectContaining({ name: "Error", message: "boom" }),
    );
  });

  it("windowErrorHandler 带位置信息与脱敏摘要", () => {
    const err = new Error("boom");
    windowErrorHandler("msg", "app.js", 12, 3, err);
    expect(error).toHaveBeenCalledWith(
      "[window]",
      "Uncaught script error @ app.js:12:3",
      expect.objectContaining({ name: "Error", message: "boom" }),
    );
  });

  it("rejectionHandler 记录未捕获 Promise 拒绝的脱敏原因", () => {
    const reason = new Error("rejected");
    rejectionHandler({ reason } as PromiseRejectionEvent);
    expect(error).toHaveBeenCalledWith(
      "[unhandledrejection]",
      "Unhandled promise rejection",
      expect.objectContaining({ name: "Error", message: "rejected" }),
    );
  });

  it("axios 错误的 Authorization 头不进全局日志", () => {
    const reason = Object.assign(new Error("request failed"), {
      code: "ERR_BAD_REQUEST",
      config: { url: "/api/v1/x", headers: { Authorization: "Bearer s3cret" } },
      response: { status: 500 },
    });
    rejectionHandler({ reason } as unknown as PromiseRejectionEvent);
    const digest = error.mock.calls[0]?.[2];
    expect(digest).toMatchObject({ code: "ERR_BAD_REQUEST", status: 500, url: "/api/v1/x" });
    expect(JSON.stringify(digest)).not.toContain("s3cret");
  });

  it("installGlobalErrorHandlers 接管 app.config.errorHandler 与 window 钩子", () => {
    const app = { config: {} } as unknown as import("vue").App;
    installGlobalErrorHandlers(app);
    expect(app.config.errorHandler).toBe(vueErrorHandler);
    expect(window.onerror).toBe(windowErrorHandler);
  });
});
