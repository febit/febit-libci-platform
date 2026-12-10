<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { JobVO } from "@/api/schema";
import type { AccessDecision, AdminCode, MemberCode } from "@/domain/permission";
import { computed } from "vue";
import { useI18n } from "vue-i18n";
import IconLucideXCircle from "~icons/lucide/x-circle";
import IconTdesignReplay from "~icons/tdesign/replay";
import { jobAttemptPath, JobAttemptsApi } from "@/api";
import { useProjectScope } from "@/composables";
import { isJobAttemptCancelable, isJobAttemptRetryable, isPipelineRetryable } from "@/domain/pipeline";
import { ProjScope } from "@/domain/project-scopes";

type AttemptAction = (job: JobVO, attempt: number) => Promise<unknown>;
type ControlCode = MemberCode | AdminCode | (MemberCode | AdminCode)[];

const props = withDefaults(
  defineProps<{
    job: JobVO;
    /** Set when the panel banner already offers the gate: skipping is the same transition as canceling. */
    hideCancel?: boolean;
    readonly?: boolean;
    canControl?: ControlCode;
    retryAction?: AttemptAction;
    cancelAction?: AttemptAction;
  }>(),
  { hideCancel: false, readonly: false, canControl: undefined, retryAction: undefined, cancelAction: undefined },
);

const emit = defineEmits<{
  (e: "retried"): void;
  (e: "cancelled"): void;
}>();

const { t } = useI18n();
const project = useProjectScope();

const controlCode = computed<ControlCode>(() => props.canControl ?? ProjScope.JobControl);
const canAny = computed(() => Array.isArray(controlCode.value));

function retryDecision(): AccessDecision {
  if (props.readonly || (props.canControl == null && project.brief?.archived)) {
    return t("base.status.archivedReadonly");
  }
  const attemptStatus = props.job.latestAttempt?.status;
  if (!attemptStatus) {
    return t("entity.job.status.noAttempt.label");
  }
  if (!isJobAttemptRetryable(attemptStatus)) {
    return t("entity.job.action.retry.tooltip");
  }
  // Backend contract: retry also requires a retryable pipeline status.
  const pipelineStatus = props.job.pipeline?.status;
  if (pipelineStatus != null && !isPipelineRetryable(pipelineStatus)) {
    return t("entity.job.action.retry.pipelineNotRetryable.tooltip");
  }
  return true;
}

function cancelDecision(): AccessDecision {
  if (props.readonly || (props.canControl == null && project.brief?.archived)) {
    return t("base.status.archivedReadonly");
  }
  const attemptStatus = props.job.latestAttempt?.status;
  if (!attemptStatus) {
    return t("entity.job.status.noAttempt.label");
  }
  return isJobAttemptCancelable(attemptStatus) ? true : t("entity.job.action.cancel.tooltip");
}

function retry(): Promise<void> {
  const path = jobAttemptPath(props.job);
  const injected = props.retryAction;
  const action = injected ? () => injected(props.job, path.attempt) : () => JobAttemptsApi.retry(path);
  return Promise.resolve(action()).then(() => emit("retried"));
}

function cancel(): Promise<void> {
  const path = jobAttemptPath(props.job);
  const injected = props.cancelAction;
  const action = injected ? () => injected(props.job, path.attempt) : () => JobAttemptsApi.cancel(path);
  return Promise.resolve(action()).then(() => emit("cancelled"));
}
</script>

<template>
  <div class="libci-job-actions">
    <ActionButton
      :access-decision="() => retryDecision()"
      :action="retry"
      :can="controlCode"
      :can-any="canAny"
      :confirm-title="t('entity.job.action.retry.confirm')"
      :icon="IconTdesignReplay"
      :tooltip="t('base.action.retry.label')"
      confirm
      size="tiny"
      tone="teal"
    />
    <ActionButton
      v-if="!hideCancel"
      :access-decision="() => cancelDecision()"
      :action="cancel"
      :can="controlCode"
      :can-any="canAny"
      :confirm-title="t('entity.job.action.cancel.confirm')"
      :icon="IconLucideXCircle"
      :tooltip="t('base.action.cancel.label')"
      confirm
      size="tiny"
      tone="danger"
    />
  </div>
</template>

<style scoped>
.libci-job-actions {
  display: flex;
  align-items: center;
  gap: var(--space-6);
  flex-shrink: 0;
}
</style>
