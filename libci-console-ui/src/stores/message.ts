/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { defineStore } from "pinia";
import { ref } from "vue";
import { FEEDBACK_QUEUE_LIMIT } from "./errorLog";

export interface MessageItem {
  id: string;
  kind: "success" | "info" | "warning" | "error";
  message: string;
  ttl: number;
}

// A throttled tab must not accumulate messages forever.

export const useMessageStore = defineStore("message", () => {
  const messages = ref<MessageItem[]>([]);

  let seq = 0;

  function nextId(): string {
    seq += 1;
    return `message-${seq}-${Date.now()}`;
  }

  function push(item: Omit<MessageItem, "id">): string {
    const id = nextId();
    messages.value.push({ ...item, id });
    if (messages.value.length > FEEDBACK_QUEUE_LIMIT) {
      messages.value.splice(0, messages.value.length - FEEDBACK_QUEUE_LIMIT);
    }
    return id;
  }

  function dismiss(id: string) {
    const idx = messages.value.findIndex(m => m.id === id);
    if (idx >= 0) {
      messages.value.splice(idx, 1);
    }
  }

  return {
    messages,
    push,
    dismiss,
  };
});
