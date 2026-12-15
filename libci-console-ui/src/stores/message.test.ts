/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { FEEDBACK_QUEUE_LIMIT } from "@/stores/errorLog";
import { useMessageStore } from "@/stores/message";
import { setupPinia } from "@/test-utils/pinia";
import { beforeEach, describe, expect, it } from "vitest";

describe("stores/message", () => {
  beforeEach(setupPinia);

  it("push returns unique id, drops oldest past limit", () => {
    const store = useMessageStore();
    const ids: string[] = [];
    for (let i = 0; i < FEEDBACK_QUEUE_LIMIT + 2; i += 1) {
      ids.push(store.push({ kind: "info", message: `m${i}`, ttl: 1000 }));
    }

    expect(new Set(ids).size).toBe(ids.length);
    expect(store.messages).toHaveLength(FEEDBACK_QUEUE_LIMIT);
    expect(store.messages[0]!.message).toBe("m2");
    expect(store.messages.at(-1)!.message).toBe(`m${FEEDBACK_QUEUE_LIMIT + 1}`);
  });

  it("dismiss removes only given id", () => {
    const store = useMessageStore();
    const first = store.push({ kind: "success", message: "ok", ttl: 1000 });
    const second = store.push({ kind: "warning", message: "warn", ttl: 1000 });

    store.dismiss("missing");
    expect(store.messages).toHaveLength(2);

    store.dismiss(first);
    expect(store.messages.map(m => m.id)).toEqual([second]);
  });
});
