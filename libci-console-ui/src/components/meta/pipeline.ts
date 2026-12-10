/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { JobAttemptStatus, PipelineStatus, PipelineVO } from "@/api/schema";
import type { AccessDecision } from "@/domain/permission";
import type { RagLevel } from "@/domain/pipeline";
import { isPipelineTerminal, jobAttemptAnimOf } from "@/domain/pipeline";
import type { FeedbackNotifyOptions } from "@/shared/composables/useFeedback";
import i18n from "@/i18n";
import { STATUS_COLOR_VARS } from "@/shared/utils/statusColors";

const RAG_TOKENS: Record<RagLevel, { tone: string }> = {
  red: { tone: STATUS_COLOR_VARS.danger },
  amber: { tone: STATUS_COLOR_VARS.warning },
  green: { tone: STATUS_COLOR_VARS.success },
  grey: { tone: STATUS_COLOR_VARS.neutral },
  blue: { tone: STATUS_COLOR_VARS.info },
};

export function ragBorder(level: RagLevel): string {
  return RAG_TOKENS[level].tone;
}

/** Label ink from the same tone as the frame, mixed toward body text so it stays readable in both themes. */
export function ragText(level: RagLevel): string {
  return `color-mix(in srgb, ${RAG_TOKENS[level].tone} 55%, var(--libci-color-text-primary))`;
}

export function jobStatusAnimClass(status: JobAttemptStatus): string {
  const animation = jobAttemptAnimOf(status);
  return animation === "none" ? "" : `libci-status-${animation}`;
}

/** A permission denial outranks the lifecycle verdict. */
export function pipelineRerunDecision(
  status: PipelineStatus | null | undefined,
  canManage: AccessDecision,
): AccessDecision {
  if (typeof canManage === "string") {
    return canManage;
  }
  // Rerun requires a terminal pipeline; "retryable" is the job-retry contract and is not interchangeable.
  return isPipelineTerminal(status) ? true : i18n.global.t("entity.pipeline.action.rerun.notRerunnable.label");
}

export function pipelineCancelDecision(
  status: PipelineStatus | null | undefined,
  canManage: AccessDecision,
): AccessDecision {
  if (typeof canManage === "string") {
    return canManage;
  }
  // RUNNING takes the normal path; the other live states reach force-cancel after the normal call reports a missing runtime state.
  const cancelable = new Set<PipelineStatus>(["created", "running", "retry_resetting", "canceling"]);
  return status != null && cancelable.has(status)
    ? true
    : i18n.global.t("entity.pipeline.action.cancel.notCancelable.label");
}

function pipelineRunNotice(
  message: string,
  detail: string | undefined,
  pipelineId: number | undefined,
  openPipeline: (pipelineId: number) => void,
): FeedbackNotifyOptions {
  return {
    kind: "success",
    message,
    detail,
    ttl: 8000,
    action:
      pipelineId == null
        ? undefined
        : {
            label: i18n.global.t("feat.projectPipelines.feedback.action.view.label"),
            run: () => openPipeline(pipelineId),
          },
  };
}

export function pipelineTriggeredNotice(
  pipeline: Pick<PipelineVO, "iid" | "id">,
  openPipeline: (pipelineId: number) => void,
): FeedbackNotifyOptions {
  return pipelineRunNotice(
    i18n.global.t("feat.projectPipelines.feedback.triggered.title"),
    i18n.global.t("feat.projectPipelines.feedback.triggered.desc", { iid: pipeline.iid }),
    pipeline.id,
    openPipeline,
  );
}

export function pipelineRerunNotice(
  pipelineId: number | undefined,
  openPipeline: (pipelineId: number) => void,
): FeedbackNotifyOptions {
  return pipelineRunNotice(
    i18n.global.t("feat.projectPipelines.feedback.rerun.title"),
    i18n.global.t("feat.projectPipelines.feedback.rerun.desc"),
    pipelineId,
    openPipeline,
  );
}
