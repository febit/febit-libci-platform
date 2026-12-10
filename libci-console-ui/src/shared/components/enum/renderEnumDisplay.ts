/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { VNode } from "vue";
import { h } from "vue";
import type { EnumItem } from "@/domain/enums";
import EnumDisplay from "@/shared/components/enum/EnumDisplay.vue";

export interface RenderEnumDisplayOptions {
  size?: "small" | "medium" | "large";
  round?: boolean;
  bordered?: boolean;
  iconSize?: number;
  closable?: boolean;
  onClose?: () => void;
}

export function renderEnumDisplay(
  options: Record<string, EnumItem>,
  value: string | null | undefined,
  opts?: RenderEnumDisplayOptions,
): VNode {
  return h(EnumDisplay, {
    options,
    value: (value ?? "") as string,
    size: opts?.size ?? "small",
    round: opts?.round,
    bordered: opts?.bordered,
    iconSize: opts?.iconSize,
    closable: opts?.closable,
    onClose: opts?.onClose,
  });
}
