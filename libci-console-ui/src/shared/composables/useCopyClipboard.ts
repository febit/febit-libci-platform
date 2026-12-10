/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { useClipboard } from "@vueuse/core";
import i18n from "@/shared/i18n";

import { useFeedback } from "./useFeedback";

export interface CopyClipboard {
  copy: (text: string | undefined, successText?: string) => Promise<boolean>;
}

export function useCopyClipboard(): CopyClipboard {
  const { message } = useFeedback();
  const { copy: clipboardCopy, isSupported } = useClipboard({ legacy: true });

  async function copy(
    text: string | undefined,
    successText = i18n.global.t("cmp.copy.status.copied.label"),
  ): Promise<boolean> {
    if (!text) {
      message({ kind: "warning", message: i18n.global.t("cmp.copy.status.nothing.label") });
      return false;
    }
    if (!isSupported.value) {
      message({ kind: "warning", message: i18n.global.t("cmp.copy.status.failed.label") });
      return false;
    }
    try {
      await clipboardCopy(text);
      message({ kind: "success", message: successText });
      return true;
    } catch {
      message({ kind: "warning", message: i18n.global.t("cmp.copy.status.failed.label") });
      return false;
    }
  }

  return { copy };
}
