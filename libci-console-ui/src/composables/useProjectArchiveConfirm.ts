/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { ProjectVO } from "@/api/schema";
import { useFeedback } from "@/shared/composables/useFeedback";
import i18n from "@/shared/i18n";

/** Confirm button text must repeat the action label, not the question. */
export function useProjectArchiveConfirm(): (target: Pick<ProjectVO, "archived" | "fullPath">) => Promise<boolean> {
  const feedback = useFeedback();
  const { t } = i18n.global;
  return target =>
    feedback.modal({
      type: "warning",
      title: target.archived
        ? t("entity.project.action.unarchive.confirm.title")
        : t("entity.project.action.archive.confirm.title"),
      message: target.archived
        ? t("entity.project.action.unarchive.confirm.message", { fullPath: target.fullPath })
        : t("entity.project.action.archive.confirm.message", { fullPath: target.fullPath }),
      confirmText: target.archived
        ? t("entity.project.action.unarchive.label")
        : t("entity.project.action.archive.label"),
    });
}
