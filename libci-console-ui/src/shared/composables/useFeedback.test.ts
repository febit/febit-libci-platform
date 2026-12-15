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
describe("useFeedback (error policy routing)", () => {
  beforeEach(() => {
    push.mockClear();
  });
  afterEach(() => {
    registerFeedbackDialog(null as unknown as DialogApi);
  });

  it("validation domain with no channel -> inline, no notify or modal", () => {
    const dialog = fakeDialog();
    registerFeedbackDialog(dialog);
    useFeedback().notify(asAppError({ code: "INLINE_V1", message: "m", domain: "validation" }));

    expect(push).not.toHaveBeenCalled();
    expect(dialog.warning).not.toHaveBeenCalled();
  });

  it("permission domain -> modal (warn severity -> warning modal)", () => {
    const dialog = fakeDialog();
    registerFeedbackDialog(dialog);
    useFeedback().notify(asAppError({ code: "PERM_X", message: "m", domain: "permission" }));

    expect(dialog.warning).toHaveBeenCalled();
    expect(push).not.toHaveBeenCalled();
  });

  it("explicit channel overrides domain default (permission forced to notify)", () => {
    const dialog = fakeDialog();
    registerFeedbackDialog(dialog);
    useFeedback().notify(asAppError({ code: "PERM_Y", message: "m", domain: "permission", channel: "notify" }));

    expect(push).toHaveBeenCalledWith(expect.objectContaining({ kind: "warning" }));
    expect(dialog.warning).not.toHaveBeenCalled();
  });

  // A conflict code (409) outranks the domain default and routes to modal (a decision state).
  it("business + conflict code -> modal (warn-level warning), not notify", () => {
    const dialog = fakeDialog();
    registerFeedbackDialog(dialog);
    useFeedback().notify(asAppError({ code: "CONSOLE_MEMBER_LAST_OWNER", message: "m", domain: "business" }));

    expect(dialog.warning).toHaveBeenCalled();
    expect(push).not.toHaveBeenCalled();
  });

  it("warn notify has shorter ttl than error (4000 vs 6000)", () => {
    useFeedback().notify(asAppError({ code: "WARN_TTL", message: "m", domain: "business", severity: "warn" }));
    expect(push).toHaveBeenCalledWith(expect.objectContaining({ kind: "warning", ttl: 4000 }));
  });

  it("business + CONSOLE_PROJECT_SPACE_NOT_EMPTY -> info (L1 message, not L2 notify)", () => {
    useFeedback().notify(asAppError({ code: "CONSOLE_PROJECT_SPACE_NOT_EMPTY", message: "m", domain: "business" }));
    expect(messagePush).toHaveBeenCalledWith(expect.objectContaining({ kind: "info" }));
    expect(push).not.toHaveBeenCalled();
  });

  it("business + 5xx -> critical, still notifies as error (ttl 6000)", () => {
    useFeedback().notify(asAppError({ code: "SYS_500", message: "m", domain: "business", httpStatus: 503 }));
    expect(push).toHaveBeenCalledWith(expect.objectContaining({ kind: "error", ttl: 6000 }));
  });

  it("transport domain -> error notify (ttl 6000)", () => {
    useFeedback().notify(asAppError({ code: "NET_X", message: "m", domain: "transport" }));
    expect(push).toHaveBeenCalledWith(expect.objectContaining({ kind: "error", ttl: 6000 }));
  });

  it("retryable errors pass onRetry as an action to notify", () => {
    const onRetry = vi.fn();
    useFeedback().notify(
      asAppError({ code: "NET_RETRY", message: "m", domain: "transport", retryable: true, onRetry }),
    );
    expect(push).toHaveBeenCalledWith(expect.objectContaining({ action: expect.objectContaining({ run: onRetry }) }));
  });

  it("non-retryable errors have no action button", () => {
    useFeedback().notify(
      asAppError({ code: "NET_NORETRY", message: "m", domain: "transport", retryable: false, onRetry: vi.fn() }),
    );
    expect(push).toHaveBeenCalledWith(expect.objectContaining({ action: undefined }));
  });

  it("error.* text takes precedence (resolveErrorMessage overrides raw message)", () => {
    useFeedback().notify(asAppError({ code: "TRANSLATED", message: "raw", domain: "business" }));
    expect(push).toHaveBeenCalledWith(expect.objectContaining({ message: "T:error.TRANSLATED" }));
  });

  it("dangerConfirm -> positive button turns error red", async () => {
    const dialog = fakeDialog();
    registerFeedbackDialog(dialog);
    await useFeedback().modal({ title: "T", message: "M", dangerConfirm: true });

    expect(dialog.info).toHaveBeenCalledWith(expect.objectContaining({ positiveButtonProps: { type: "error" } }));
  });

  it("no registered dialog (outside provider) -> falls back to window.confirm", async () => {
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

  it("resolve values for confirm / cancel / close / mask click", async () => {
    const pick = (name: string) => async () => await resolveBy(o => (o[name] as (() => void) | undefined)?.());

    await expect(pick("onPositiveClick")()).resolves.toBe(true);
    await expect(pick("onNegativeClick")()).resolves.toBe(false);
    await expect(pick("onClose")()).resolves.toBe(false);
    await expect(pick("onMaskClick")()).resolves.toBe(false);
  });

  it("dedupe only applies to showError (notify), direct modal errors bypass dedupe", async () => {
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
describe("useFeedback (recent error review queue)", () => {
  beforeEach(() => {
    errorLogPush.mockClear();
    push.mockClear();
    messagePush.mockClear();
  });
  afterEach(() => {
    registerFeedbackDialog(null as unknown as DialogApi);
  });

  it("warn+ errors are queued (error kind with code/message/requestId)", () => {
    useFeedback().notify(asAppError({ code: "LOG_ERR", message: "m", domain: "transport", requestId: "rid-1" }));
    expect(errorLogPush).toHaveBeenCalledWith(
      expect.objectContaining({ kind: "error", code: "LOG_ERR", message: "m", requestId: "rid-1" }),
    );
  });

  it("warn-level (permission modal) queued as warning", () => {
    const dialog = fakeDialog();
    registerFeedbackDialog(dialog);
    useFeedback().notify(asAppError({ code: "LOG_WARN", message: "m", domain: "permission" }));
    expect(errorLogPush).toHaveBeenCalledWith(expect.objectContaining({ kind: "warning", code: "LOG_WARN" }));
  });

  it("inline (validation in form) is not queued", () => {
    useFeedback().notify(asAppError({ code: "LOG_INLINE", message: "m", domain: "validation" }));
    expect(errorLogPush).not.toHaveBeenCalled();
  });

  it("info-level (CONSOLE_PROJECT_SPACE_NOT_EMPTY L1 ack) not queued", () => {
    useFeedback().notify(asAppError({ code: "CONSOLE_PROJECT_SPACE_NOT_EMPTY", message: "m", domain: "business" }));
    expect(errorLogPush).not.toHaveBeenCalled();
  });

  it("duplicate code within 3s: shows once but review keeps two", () => {
    useFeedback().notify(asAppError({ code: "LOG_DUP", message: "m", domain: "transport" }));
    useFeedback().notify(asAppError({ code: "LOG_DUP", message: "m", domain: "transport" }));
    expect(push).toHaveBeenCalledTimes(1);
    expect(errorLogPush).toHaveBeenCalledTimes(2);
  });

  it("direct modal errors bypass showError and are not queued", async () => {
    const dialog = fakeDialog();
    registerFeedbackDialog(dialog);
    await useFeedback().modal(asAppError({ code: "LOG_MODAL", message: "m", domain: "permission" }));
    expect(dialog.warning).toHaveBeenCalled();
    expect(errorLogPush).not.toHaveBeenCalled();
  });

  it("plain text warnings (message/notify/modal) all queued for review", () => {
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

  it("non-warning side-channel acks (info/success) not queued", () => {
    useFeedback().message({ kind: "info", message: "i" });
    useFeedback().notify({ kind: "success", message: "s" });
    expect(errorLogPush).not.toHaveBeenCalled();
  });
});
