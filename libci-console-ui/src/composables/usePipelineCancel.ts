/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { PipelinesApi } from "@/api";
import { isRuntimeStateMissing } from "@/domain/error-code";
import { useFeedback } from "@/shared/composables/useFeedback";

import i18n from "@/i18n";

/**
 * Normal cancel first. When the runtime state is gone the backend cannot CAS it, so the only
 * remaining path is a forced cancel, which needs the user's explicit second confirmation.
 */
export function usePipelineCancel() {
  const feedback = useFeedback();

  async function cancel(id: number): Promise<void> {
    try {
      await PipelinesApi.cancel({ id });
      return;
    } catch (err) {
      if (!isRuntimeStateMissing(err)) {
        throw err;
      }
    }

    const confirmed = await feedback.modal({
      title: i18n.global.t("entity.pipeline.action.cancelOrphan.confirm.title"),
      message: i18n.global.t("entity.pipeline.action.cancelOrphan.confirm.message"),
      type: "warning",
      confirmText: i18n.global.t("entity.pipeline.action.cancelOrphan.label"),
      dangerConfirm: true,
    });
    if (!confirmed) {
      return;
    }
    await PipelinesApi.cancelOrphan({ id });
  }

  return { cancel };
}
