/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { beforeEach, describe, expect, it } from "vitest";
import { useNotifyStore } from "@/stores/notify";

import { setupPinia } from "@/test-utils/pinia";

describe("notify store", () => {
  beforeEach(() => {
    setupPinia();
  });

  it("starts empty", () => {
    const store = useNotifyStore();
    expect(store.notifications).toHaveLength(0);
  });

  it("push returns an id and appends to the queue", () => {
    const store = useNotifyStore();
    const id = store.push({ kind: "info", message: "hi", ttl: 3000 });
    expect(typeof id).toBe("string");
    expect(store.notifications).toHaveLength(1);
    expect(store.notifications[0]).toMatchObject({ kind: "info", message: "hi", ttl: 3000, id });
  });

  it("dismiss removes the notify by id", () => {
    const store = useNotifyStore();
    const id = store.push({ kind: "error", message: "x", ttl: 1000 });
    expect(store.notifications).toHaveLength(1);
    store.dismiss(id);
    expect(store.notifications).toHaveLength(0);
  });

  it("drops oldest past queue limit", () => {
    const store = useNotifyStore();
    for (let i = 0; i < 55; i++) {
      store.push({ kind: "info", message: `m${i}`, ttl: 3000 });
    }
    expect(store.notifications).toHaveLength(50);
    expect(store.notifications[0]?.message).toBe("m5");
  });

  it("dismiss is a no-op for unknown id", () => {
    const store = useNotifyStore();
    store.push({ kind: "info", message: "hi", ttl: 3000 });
    store.dismiss("nope");
    expect(store.notifications).toHaveLength(1);
  });
});
