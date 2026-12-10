/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { MaybeRefOrGetter } from "vue";
import { computed, toValue } from "vue";
import type { JobVO } from "@/api/schema";
import { jobAttemptPath, JobAttemptsApi } from "@/api";
import { isJobWaitManualConfirm } from "@/domain/pipeline";
import { ProjScope } from "@/domain/project-scopes";
import { useAccessStore } from "@/stores/access";

/** One verdict for the manual action: whether the latest attempt is waiting, and whether this user may act on it. */
export function useManualAction(job: MaybeRefOrGetter<JobVO | null | undefined>) {
  const access = useAccessStore();

  const waiting = computed(() => isJobWaitManualConfirm(toValue(job)?.latestAttempt));

  const actionable = computed(() => waiting.value && access.can(ProjScope.JobControl));

  function confirm(): Promise<void> {
    return JobAttemptsApi.manualConfirm(jobAttemptPath(toValue(job)));
  }

  /** Rejecting is the same `MANUAL -> CANCELED` transition as canceling, just named for the action. */
  function reject(): Promise<void> {
    return JobAttemptsApi.manualReject(jobAttemptPath(toValue(job)));
  }

  return { waiting, actionable, confirm, reject };
}
