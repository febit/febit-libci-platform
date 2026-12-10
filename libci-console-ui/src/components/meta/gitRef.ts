/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { Component } from "vue";
import { ENUMS } from "@/components/meta/enums";
import { refKindOf } from "@/domain/git-ref";

export function refIconOf(ref?: string | null): Component | undefined {
  return ENUMS.gitRefKind[refKindOf(ref)].icon;
}
