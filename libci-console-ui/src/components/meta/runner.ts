/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { RunnerScope } from "@/api/schema";
import i18n from "@/shared/i18n";

export function runnerLockedHint(scope: RunnerScope): string {
  const t = i18n.global.t;
  if (scope === "SYSTEM") {
    return t("entity.runner.props.lockedHintSystem.hint");
  }
  if (scope === "GIT_REPO") {
    return t("entity.runner.props.lockedHintGitRepo.hint");
  }
  return t("entity.runner.props.lockedHintProject.hint");
}
