/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { defineStore } from "pinia";
import { ref } from "vue";

export type ErrorLogKind = "error" | "warning";

export interface ErrorLogItem {
  id: string;
  at: number;
  kind: ErrorLogKind;
  code: string;
  message: string;
  requestId?: string;
}

export const FEEDBACK_QUEUE_LIMIT = 50;
export const ERROR_LOG_LIMIT = FEEDBACK_QUEUE_LIMIT;

export const useErrorLogStore = defineStore("errorLog", () => {
  const items = ref<ErrorLogItem[]>([]);

  let seq = 0;

  function nextId(): string {
    seq += 1;
    return `error-${seq}-${Date.now()}`;
  }

  function push(item: Omit<ErrorLogItem, "id" | "at">): string {
    const id = nextId();
    items.value.unshift({ ...item, id, at: Date.now() });
    if (items.value.length > ERROR_LOG_LIMIT) {
      items.value.splice(ERROR_LOG_LIMIT);
    }
    return id;
  }

  function dismiss(id: string): void {
    const idx = items.value.findIndex(item => item.id === id);
    if (idx >= 0) {
      items.value.splice(idx, 1);
    }
  }

  function clear(): void {
    items.value = [];
  }

  return {
    items,
    push,
    dismiss,
    clear,
  };
});
