/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { DialogApi } from "naive-ui";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";

import { asAppError } from "@/test-utils/app-error";
import { NOTIFY_TITLE, registerFeedbackDialog, useFeedback } from "./useFeedback";

const push = vi.fn();
const messagePush = vi.fn();
const errorLogPush = vi.fn();
vi.mock("@/stores/notify", () => ({
  useNotifyStore: () => ({ push, dismiss: vi.fn() }),
}));
vi.mock("@/stores/message", () => ({
  useMessageStore: () => ({ push: messagePush, dismiss: vi.fn() }),
}));
vi.mock("@/stores/errorLog", () => ({
  useErrorLogStore: () => ({ items: [], push: errorLogPush, dismiss: vi.fn(), clear: vi.fn() }),
}));
vi.mock("@/shared/i18n", async () => {
  const { mockSharedI18n } = await import("@/test-utils/i18n");
  return mockSharedI18n();
});

function fakeDialog(): DialogApi {
  const call = (opts: { onPositiveClick?: () => void }) => {
    opts.onPositiveClick?.();
    return Promise.resolve(true);
  };
  return {
    error: vi.fn(call),
    warning: vi.fn(call),
    info: vi.fn(call),
    success: vi.fn(call),
  } as unknown as DialogApi;
}

describe("useFeedback", () => {
  beforeEach(() => {
    push.mockClear();
  });
  afterEach(() => {
    registerFeedbackDialog(null as unknown as DialogApi);
  });

  it("returns the message / notify / modal verbs", () => {
    const fb = useFeedback();
    expect(typeof fb.message).toBe("function");
    expect(typeof fb.notify).toBe("function");
    expect(typeof fb.modal).toBe("function");
  });

  it("notify(string) pushes an info notify", () => {
    useFeedback().notify("hi");
    expect(push).toHaveBeenCalledWith(expect.objectContaining({ kind: "info", message: "hi", ttl: 3000 }));
  });

  it("notify(options) honors kind and ttl", () => {
    useFeedback().notify({ kind: "error", message: "x" });
    expect(push).toHaveBeenCalledWith(expect.objectContaining({ kind: "error", message: "x", ttl: 6000 }));
  });

  it("notify(AppError) routes a business error to a notify with the resolved message", () => {
    useFeedback().notify(asAppError({ code: "boom", message: "orig", domain: "business" }));
    expect(push).toHaveBeenCalledWith(expect.objectContaining({ kind: "error", message: "T:error.boom", ttl: 6000 }));
  });

  it("dedups identical error codes within the window", () => {
    const fb = useFeedback();
    fb.notify(asAppError({ code: "dup1", message: "m", domain: "business" }));
    fb.notify(asAppError({ code: "dup1", message: "m", domain: "business" }));
    expect(push).toHaveBeenCalledTimes(1);
  });

  it("conflict error opens a modal via the registered dialog", async () => {
    const dialog = fakeDialog();
    registerFeedbackDialog(dialog);
    const ok = await useFeedback().modal(
      asAppError({ code: "CONSOLE_NAME_CONFLICT", message: "m", domain: "business" }),
    );
    expect(dialog.warning).toHaveBeenCalled();
    expect(ok).toBe(true);
  });

  it("modal(options) opens a dialog with confirm / cancel defaults", async () => {
    const dialog = fakeDialog();
    registerFeedbackDialog(dialog);
    const ok = await useFeedback().modal({ title: "T", message: "M", type: "info" });
    expect(dialog.info).toHaveBeenCalledWith(
      expect.objectContaining({
        title: "T",
        content: "M",
        positiveText: "T:base.action.confirm.label",
        negativeText: "T:base.action.cancel.label",
      }),
    );
    expect(ok).toBe(true);
  });

  it("nOTIFY_TITLE exposes titles only for warning / error", () => {
    expect(NOTIFY_TITLE.success).toBeUndefined();
    expect(NOTIFY_TITLE.info).toBeUndefined();
    expect(NOTIFY_TITLE.warning).toBe("T:cmp.feedback.titleWarn");
    expect(NOTIFY_TITLE.error).toBe("T:cmp.feedback.titleError");
  });
});

// Locks each channel / severity / ttl route, the only bridge from domain errors to site-wide presentation.
describe("useFeedback（错误策略路由）", () => {
  beforeEach(() => {
    push.mockClear();
  });
  afterEach(() => {
    registerFeedbackDialog(null as unknown as DialogApi);
  });

  it("validation 域无显式 channel → inline，不 notify 也不弹窗", () => {
    const dialog = fakeDialog();
    registerFeedbackDialog(dialog);
    useFeedback().notify(asAppError({ code: "INLINE_V1", message: "m", domain: "validation" }));

    expect(push).not.toHaveBeenCalled();
    expect(dialog.warning).not.toHaveBeenCalled();
  });

  it("permission 域 → modal（severity warn → warning 弹窗）", () => {
    const dialog = fakeDialog();
    registerFeedbackDialog(dialog);
    useFeedback().notify(asAppError({ code: "PERM_X", message: "m", domain: "permission" }));

    expect(dialog.warning).toHaveBeenCalled();
    expect(push).not.toHaveBeenCalled();
  });

  it("显式 channel 覆盖域默认（permission 域强制 notify）", () => {
    const dialog = fakeDialog();
    registerFeedbackDialog(dialog);
    useFeedback().notify(asAppError({ code: "PERM_Y", message: "m", domain: "permission", channel: "notify" }));

    expect(push).toHaveBeenCalledWith(expect.objectContaining({ kind: "warning" }));
    expect(dialog.warning).not.toHaveBeenCalled();
  });

  // A conflict code (409) outranks the domain default and routes to modal (a decision state).
  it("business + 冲突码 → 升级为 modal（warn 级 warning 弹窗），不走 notify", () => {
    const dialog = fakeDialog();
    registerFeedbackDialog(dialog);
    useFeedback().notify(asAppError({ code: "CONSOLE_MEMBER_LAST_OWNER", message: "m", domain: "business" }));

    expect(dialog.warning).toHaveBeenCalled();
    expect(push).not.toHaveBeenCalled();
  });

  it("warn 级 notify 的 ttl 短于 error 级（4000 vs 6000）", () => {
    useFeedback().notify(asAppError({ code: "WARN_TTL", message: "m", domain: "business", severity: "warn" }));
    expect(push).toHaveBeenCalledWith(expect.objectContaining({ kind: "warning", ttl: 4000 }));
  });

  it("business + CONSOLE_PROJECT_SPACE_NOT_EMPTY → info 级（非错误，走 L1 message 而非 L2 notify）", () => {
    useFeedback().notify(asAppError({ code: "CONSOLE_PROJECT_SPACE_NOT_EMPTY", message: "m", domain: "business" }));
    expect(messagePush).toHaveBeenCalledWith(expect.objectContaining({ kind: "info" }));
    expect(push).not.toHaveBeenCalled();
  });

  it("business + 5xx → critical，仍以 error 形态 notify（ttl 6000）", () => {
    useFeedback().notify(asAppError({ code: "SYS_500", message: "m", domain: "business", httpStatus: 503 }));
    expect(push).toHaveBeenCalledWith(expect.objectContaining({ kind: "error", ttl: 6000 }));
  });

  it("transport 域 → error 级 error notify（ttl 6000）", () => {
    useFeedback().notify(asAppError({ code: "NET_X", message: "m", domain: "transport" }));
    expect(push).toHaveBeenCalledWith(expect.objectContaining({ kind: "error", ttl: 6000 }));
  });

  it("retryable 错误把 onRetry 包成 action 交给 notify", () => {
    const onRetry = vi.fn();
    useFeedback().notify(
      asAppError({ code: "NET_RETRY", message: "m", domain: "transport", retryable: true, onRetry }),
    );
    expect(push).toHaveBeenCalledWith(expect.objectContaining({ action: expect.objectContaining({ run: onRetry }) }));
  });

  it("非 retryable 错误不携带动作按钮", () => {
    useFeedback().notify(
      asAppError({ code: "NET_NORETRY", message: "m", domain: "transport", retryable: false, onRetry: vi.fn() }),
    );
    expect(push).toHaveBeenCalledWith(expect.objectContaining({ action: undefined }));
  });

  it("错误文案以 error.* 为权威（resolveErrorMessage 覆盖后端原始 message）", () => {
    useFeedback().notify(asAppError({ code: "TRANSLATED", message: "raw", domain: "business" }));
    expect(push).toHaveBeenCalledWith(expect.objectContaining({ message: "T:error.TRANSLATED" }));
  });

  it("dangerConfirm → positive 按钮转为 error 红", async () => {
    const dialog = fakeDialog();
    registerFeedbackDialog(dialog);
    await useFeedback().modal({ title: "T", message: "M", dangerConfirm: true });

    expect(dialog.info).toHaveBeenCalledWith(expect.objectContaining({ positiveButtonProps: { type: "error" } }));
  });

  it("未注册 dialog（脱离 provider）→ 降级 window.confirm", async () => {
    registerFeedbackDialog(null as unknown as DialogApi);
    const confirmSpy = vi.spyOn(window, "confirm").mockReturnValue(true);

    const ok = await useFeedback().modal({ title: "T", message: "M" });
    expect(confirmSpy).toHaveBeenCalledWith("T\n\nM");
    expect(ok).toBe(true);
    confirmSpy.mockRestore();
  });

  // Only positive resolves true; cancel, close and mask click all dismiss.
  async function resolveBy(trigger: (opts: Record<string, unknown>) => void): Promise<boolean> {
    let captured: Record<string, unknown> = {};
    const dialog = {
      info: vi.fn((opts: Record<string, unknown>) => {
        captured = opts;
      }),
      warning: vi.fn(),
      error: vi.fn(),
      success: vi.fn(),
    } as unknown as DialogApi;
    registerFeedbackDialog(dialog);

    const pending = useFeedback().modal({ title: "T", message: "M" });
    trigger(captured);
    return pending;
  }

  it("确认 / 取消 / 关闭 / 遮罩点击的解析值", async () => {
    const pick = (name: string) => async () => await resolveBy(o => (o[name] as (() => void) | undefined)?.());

    await expect(pick("onPositiveClick")()).resolves.toBe(true);
    await expect(pick("onNegativeClick")()).resolves.toBe(false);
    await expect(pick("onClose")()).resolves.toBe(false);
    await expect(pick("onMaskClick")()).resolves.toBe(false);
  });

  it("去重只作用于 showError（notify 入口），modal 直传错误不经去重", async () => {
    const dialog = fakeDialog();
    registerFeedbackDialog(dialog);
    const err = asAppError({ code: "DUP_MODAL", message: "m", domain: "permission" });

    await useFeedback().modal(err);
    await useFeedback().modal(err);
    expect(dialog.warning).toHaveBeenCalledTimes(2);

    // notify dedupes: the same code pops once per window.
    useFeedback().notify(asAppError({ code: "DUP_NOTIFY", message: "m", domain: "permission" }));
    useFeedback().notify(asAppError({ code: "DUP_NOTIFY", message: "m", domain: "permission" }));
    expect(dialog.warning).toHaveBeenCalledTimes(3);
  });
});

// The recent-error log is independent of presentation: the 3s dedupe suppresses popups only.
describe("useFeedback（最近错误回看队列）", () => {
  beforeEach(() => {
    errorLogPush.mockClear();
    push.mockClear();
    messagePush.mockClear();
  });
  afterEach(() => {
    registerFeedbackDialog(null as unknown as DialogApi);
  });

  it("warn+ 错误呈现时入队（error kind，携带 code/message/requestId）", () => {
    useFeedback().notify(asAppError({ code: "LOG_ERR", message: "m", domain: "transport", requestId: "rid-1" }));
    expect(errorLogPush).toHaveBeenCalledWith(
      expect.objectContaining({ kind: "error", code: "LOG_ERR", message: "m", requestId: "rid-1" }),
    );
  });

  it("warn 级（permission modal）入队为 warning", () => {
    const dialog = fakeDialog();
    registerFeedbackDialog(dialog);
    useFeedback().notify(asAppError({ code: "LOG_WARN", message: "m", domain: "permission" }));
    expect(errorLogPush).toHaveBeenCalledWith(expect.objectContaining({ kind: "warning", code: "LOG_WARN" }));
  });

  it("inline（validation 落表单）不入队", () => {
    useFeedback().notify(asAppError({ code: "LOG_INLINE", message: "m", domain: "validation" }));
    expect(errorLogPush).not.toHaveBeenCalled();
  });

  it("info 级（CONSOLE_PROJECT_SPACE_NOT_EMPTY L1 轻回执）不入队", () => {
    useFeedback().notify(asAppError({ code: "CONSOLE_PROJECT_SPACE_NOT_EMPTY", message: "m", domain: "business" }));
    expect(errorLogPush).not.toHaveBeenCalled();
  });

  it("3s 窗口内重复 code：只弹一次但回看保留两次", () => {
    useFeedback().notify(asAppError({ code: "LOG_DUP", message: "m", domain: "transport" }));
    useFeedback().notify(asAppError({ code: "LOG_DUP", message: "m", domain: "transport" }));
    expect(push).toHaveBeenCalledTimes(1);
    expect(errorLogPush).toHaveBeenCalledTimes(2);
  });

  it("modal 直传错误不经过 showError，不入队", async () => {
    const dialog = fakeDialog();
    registerFeedbackDialog(dialog);
    await useFeedback().modal(asAppError({ code: "LOG_MODAL", message: "m", domain: "permission" }));
    expect(dialog.warning).toHaveBeenCalled();
    expect(errorLogPush).not.toHaveBeenCalled();
  });

  it("纯文本 warning（message/notify/modal）统一入队回看", () => {
    useFeedback().message({ kind: "warning", message: "w-msg" });
    useFeedback().notify({ kind: "warning", message: "w-notify" });
    const dialog = fakeDialog();
    registerFeedbackDialog(dialog);
    void useFeedback().modal({ title: "T", message: "w-modal", type: "warning" });

    expect(errorLogPush).toHaveBeenCalledWith(
      expect.objectContaining({ kind: "warning", code: "WARN", message: "w-msg" }),
    );
    expect(errorLogPush).toHaveBeenCalledWith(
      expect.objectContaining({ kind: "warning", code: "WARN", message: "w-notify" }),
    );
    expect(errorLogPush).toHaveBeenCalledWith(
      expect.objectContaining({ kind: "warning", code: "WARN", message: "w-modal" }),
    );
  });

  it("非 warning 的旁路回执（info/success）不入队", () => {
    useFeedback().message({ kind: "info", message: "i" });
    useFeedback().notify({ kind: "success", message: "s" });
    expect(errorLogPush).not.toHaveBeenCalled();
  });
});
