/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { DialogApi } from "naive-ui";
import type { VNode } from "vue";
import { h } from "vue";
import type { AppError, Channel, ErrorDomain, Severity } from "@/shared/contract";
import type { NotifyAction, NotifyItem } from "@/stores/notify";
import { useNotifyStore } from "@/stores/notify";
import { isConflictError } from "@/domain/error-code";
import { normalizeError } from "@/shared/http/error";

import i18n from "@/shared/i18n";
import { resolveErrorMessage } from "@/shared/i18n/errors";
import { logger } from "@/shared/utils/logger";
import { useErrorLogStore } from "@/stores/errorLog";
import { useMessageStore } from "@/stores/message";

export type FeedbackKind = "success" | "info" | "warning" | "error";

export interface FeedbackMessageOptions {
  kind?: FeedbackKind;
  message: string;
  ttl?: number;
}

export interface FeedbackNotifyOptions {
  kind?: FeedbackKind;
  message: string;
  ttl?: number;
  /** Single action button; retry and navigation share this slot. */
  action?: NotifyAction;
  detail?: string;
}

export interface FeedbackModalOptions {
  title: string;
  message?: string;
  type?: FeedbackKind;
  confirmText?: string;
  cancelText?: string;
  dangerConfirm?: boolean;
}

let dialogApi: DialogApi | null = null;

export function registerFeedbackDialog(api: DialogApi): void {
  dialogApi = api;
}

const DOMAIN_CHANNEL: Partial<Record<ErrorDomain, Channel>> = {
  permission: "modal",
  validation: "inline",
};

const DOMAIN_SEVERITY: Record<ErrorDomain, Severity> = {
  transport: "error",
  permission: "warn",
  validation: "warn",
  business: "error",
};

const SEVERITY_META: Record<Severity, { dialog: FeedbackKind; titleKey: string; kind: FeedbackKind }> = {
  critical: { dialog: "error", titleKey: "cmp.feedback.titleError", kind: "error" },
  error: { dialog: "error", titleKey: "cmp.feedback.titleError", kind: "error" },
  warn: { dialog: "warning", titleKey: "cmp.feedback.titleWarn", kind: "warning" },
  info: { dialog: "info", titleKey: "cmp.feedback.titleInfo", kind: "info" },
};

export const NOTIFY_TITLE: Record<FeedbackKind, string | undefined> = {
  success: undefined,
  info: undefined,
  get warning() {
    return i18n.global.t("cmp.feedback.titleWarn");
  },
  get error() {
    return i18n.global.t("cmp.feedback.titleError");
  },
};

function decideChannel(err: AppError): Channel {
  if (isConflictError(err)) {
    return "modal";
  }
  const domainChannel = DOMAIN_CHANNEL[err.domain];
  if (domainChannel) {
    return domainChannel;
  }
  return decideSeverity(err) === "info" ? "message" : "notify";
}

function decideSeverity(err: AppError): Severity {
  if (err.severity) {
    return err.severity;
  }
  if (isConflictError(err)) {
    return "warn";
  }
  if (err.code === "CONSOLE_PROJECT_SPACE_NOT_EMPTY") {
    return "info";
  }
  if (err.domain === "business" && err.httpStatus && err.httpStatus >= 500) {
    return "critical";
  }
  return DOMAIN_SEVERITY[err.domain];
}

const DEFAULT_TTL: Record<FeedbackKind, number> = {
  success: 3000,
  info: 3000,
  warning: 4000,
  error: 6000,
};

const DEDUP_WINDOW_MS = 3000;
const recentlyShownErrors: { key: string; at: number }[] = [];

/** Status-derived codes are shared by every 4xx/5xx: dedupe on the visible text too, or a second failure is swallowed. */
function dedupeKey(error: AppError): string {
  return `${error.code}|${error.httpStatus ?? ""}|${error.message}`;
}

function recordShown(error: AppError): boolean {
  const now = Date.now();
  pruneExpiredShown(now);
  const key = dedupeKey(error);
  if (recentlyShownErrors.some(entry => entry.key === key)) {
    return false;
  }
  recentlyShownErrors.push({ key, at: now });
  return true;
}

function pruneExpiredShown(now: number): void {
  for (let i = recentlyShownErrors.length - 1; i >= 0; i--) {
    const entry = recentlyShownErrors[i];
    if (entry && now - entry.at >= DEDUP_WINDOW_MS) {
      recentlyShownErrors.splice(i, 1);
    }
  }
}

function pushMessage(kind: FeedbackKind, message: string, ttl: number): void {
  useMessageStore().push({ kind, message, ttl });
}

function pushNotify(item: Omit<NotifyItem, "id">): void {
  useNotifyStore().push(item);
}

/** Never log AppErrors here: showError already recorded them and a second entry would duplicate. */
function logWarning(message: string): void {
  useErrorLogStore().push({ kind: "warning", code: "WARN", message });
}

function notify(input: string | FeedbackNotifyOptions | AppError): void {
  if (typeof input === "string") {
    pushNotify({ kind: "info", message: input, ttl: DEFAULT_TTL.info });
    return;
  }
  if ("code" in input) {
    showError(input);
    return;
  }
  const kind = input.kind ?? "info";
  if (kind === "warning") {
    logWarning(input.message);
  }
  pushNotify({
    kind,
    message: input.message,
    ttl: input.ttl ?? DEFAULT_TTL[kind],
    action: input.action,
    detail: input.detail,
  });
}

function message(input: string | FeedbackMessageOptions | AppError): void {
  if (typeof input === "string") {
    pushMessage("info", input, DEFAULT_TTL.info);
    return;
  }
  if ("code" in input) {
    showError(input);
    return;
  }
  const kind = input.kind ?? "info";
  if (kind === "warning") {
    logWarning(input.message);
  }
  pushMessage(kind, input.message, input.ttl ?? DEFAULT_TTL[kind]);
}

/** Keep every occurrence (dedupe suppresses popups only); skip inline and info, already visible in place. */
function logErrorEntry(err: AppError, channel: Channel, severity: Severity): void {
  if (channel === "inline" || severity === "info") {
    return;
  }
  useErrorLogStore().push({
    kind: severity === "warn" ? "warning" : "error",
    code: err.code,
    message: err.message,
    requestId: err.requestId,
  });
}

function presentError(err: AppError, channel: Channel, severity: Severity, text: string): void {
  if (channel === "inline") {
    return;
  }
  if (channel === "modal") {
    void openErrorModal(err);
    return;
  }

  const kind = SEVERITY_META[severity].kind;
  if (channel === "message") {
    pushMessage(kind, text, DEFAULT_TTL[kind]);
    return;
  }
  pushNotify({
    kind,
    message: text,
    ttl: DEFAULT_TTL[kind],
    action: err.retryable ? retryAction(err.onRetry) : undefined,
    detail: requestIdDetail(err),
  });
}

/** Labelled here, not by the caller: the retry verb belongs to the presenter, not to each error site. */
function retryAction(run: (() => void) | undefined): NotifyAction | undefined {
  return run ? { label: i18n.global.t("cmp.state.action.retry.label"), run } : undefined;
}

function showError(err: AppError): void {
  const channel = err.channel ?? decideChannel(err);
  const severity = err.severity ?? decideSeverity(err);

  logErrorEntry(err, channel, severity);
  if (!recordShown(err)) {
    return;
  }
  presentError(err, channel, severity, resolveErrorMessage(err.code, err.message));
}

function requestIdDetail(err: AppError): string | undefined {
  return err.requestId ? i18n.global.t("cmp.feedback.requestId", { id: err.requestId }) : undefined;
}

function renderErrorContent(text: string, detail: string): () => VNode {
  return () =>
    h("div", { style: { whiteSpace: "pre-line" } }, [
      text,
      h(
        "div",
        {
          style: {
            opacity: "0.65",
            fontSize: "12px",
            lineHeight: "18px",
            marginTop: "4px",
            wordBreak: "break-all",
          },
        },
        detail,
      ),
    ]);
}

interface DialogOpenOptions {
  title: string;
  message: string | (() => VNode);
  type: FeedbackKind;
  positiveText?: string;
  negativeText?: string;
  dangerConfirm?: boolean;
}

function openDialog(opts: DialogOpenOptions): Promise<boolean> {
  if (!dialogApi) {
    logger.warn("feedback", "NDialogProvider is not mounted, falling back to window.confirm");
    return Promise.resolve(window.confirm(`${opts.title}\n\n${opts.message}`));
  }
  const api = dialogApi;
  const positiveButtonProps = opts.dangerConfirm ? { type: "error" as const } : undefined;
  return new Promise<boolean>(resolve => {
    api[opts.type]({
      title: opts.title,
      content: opts.message,
      positiveText: opts.positiveText ?? i18n.global.t("base.action.confirm.label"),
      negativeText: opts.negativeText,
      positiveButtonProps,
      onPositiveClick: () => resolve(true),
      onNegativeClick: () => resolve(false),
      onClose: () => resolve(false),
      onMaskClick: () => resolve(false),
    });
  });
}

function openErrorModal(err: AppError): Promise<boolean> {
  const severity = err.severity ?? decideSeverity(err);
  const meta = SEVERITY_META[severity];
  const detail = requestIdDetail(err);
  const text = resolveErrorMessage(err.code, err.message);
  return openDialog({
    title: i18n.global.t(meta.titleKey),
    message: detail ? renderErrorContent(text, detail) : text,
    type: meta.dialog,
    positiveText: i18n.global.t("cmp.feedback.action.gotIt.label"),
  });
}

function modal(opts: FeedbackModalOptions | AppError): Promise<boolean> {
  if ("code" in opts) {
    return openErrorModal(opts);
  }
  if ((opts.type ?? "info") === "warning" && opts.message) {
    logWarning(opts.message);
  }
  return openDialog({
    title: opts.title,
    message: opts.message ?? "",
    type: opts.type ?? "info",
    positiveText: opts.confirmText ?? i18n.global.t("base.action.confirm.label"),
    negativeText: opts.cancelText ?? i18n.global.t("base.action.cancel.label"),
    dangerConfirm: opts.dangerConfirm,
  });
}

export interface Feedback {
  message: (input: string | FeedbackMessageOptions | AppError) => void;
  notify: (input: string | FeedbackNotifyOptions | AppError) => void;
  modal: (opts: FeedbackModalOptions | AppError) => Promise<boolean>;
}

const instance: Feedback = { message, notify, modal };

/** For flow-less catch blocks only; prefer useMutation / useFetch, which own error presentation. */
export function notifyError(caught: unknown): void {
  useFeedback().notify(normalizeError(caught));
}

export function useFeedback(): Feedback {
  return instance;
}
