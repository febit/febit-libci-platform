/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { defineStore } from "pinia";
import { ref } from "vue";
import { FEEDBACK_QUEUE_LIMIT } from "./errorLog";

export interface NotifyAction {
  label: string;
  run: () => void;
}

export interface NotifyItem {
  id: string;
  kind: "success" | "info" | "warning" | "error";
  message: string;
  detail?: string;
  action?: NotifyAction;
  ttl: number;
}

// A throttled tab must not accumulate notifications (and their closures) forever.

export const useNotifyStore = defineStore("notify", () => {
  const notifications = ref<NotifyItem[]>([]);

  let seq = 0;

  function nextId(): string {
    seq += 1;
    return `notify-${seq}-${Date.now()}`;
  }

  function push(item: Omit<NotifyItem, "id">): string {
    const id = nextId();
    notifications.value.push({ ...item, id });
    if (notifications.value.length > FEEDBACK_QUEUE_LIMIT) {
      notifications.value.splice(0, notifications.value.length - FEEDBACK_QUEUE_LIMIT);
    }
    return id;
  }

  function dismiss(id: string) {
    const idx = notifications.value.findIndex(t => t.id === id);
    if (idx >= 0) {
      notifications.value.splice(idx, 1);
    }
  }

  return {
    notifications,
    push,
    dismiss,
  };
});
