/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { createPinia, setActivePinia } from "pinia";

export function setupPinia(): void {
  setActivePinia(createPinia());
}
