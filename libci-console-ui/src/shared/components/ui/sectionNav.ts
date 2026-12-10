/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { Component } from "vue";

/** Contract: `key` maps to the `[data-section]` marker in the content area. */
export interface SectionNavItem<K extends string = string> {
  key: K;
  label: string;
  icon: Component;
  danger?: boolean;
}
