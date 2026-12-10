/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { Component, VNode } from "vue";
import { h } from "vue";
import { NIcon } from "naive-ui";

export function renderMenuIcon(icon: Component, size = 18): () => VNode {
  return () => h(NIcon, { size }, { default: () => h(icon) });
}
