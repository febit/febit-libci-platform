/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { beforeEach, describe, expect, it } from "vitest";
import { ERROR_LOG_LIMIT, useErrorLogStore } from "@/stores/errorLog";

import { setupPinia } from "@/test-utils/pinia";

describe("errorLog store", () => {
  beforeEach(() => {
    setupPinia();
  });

  it("starts empty", () => {
    expect(useErrorLogStore().items).toHaveLength(0);
  });

  it("push puts newest first with fields", () => {
    const store = useErrorLogStore();
    store.push({ kind: "error", code: "HTTP_500", message: "m", requestId: "rid-1" });
    store.push({ kind: "warning", code: "RUNNER_OFFLINE", message: "w" });

    expect(store.items).toHaveLength(2);
    expect(store.items[0]).toMatchObject({
      kind: "warning",
      code: "RUNNER_OFFLINE",
      message: "w",
    });
    expect(store.items[1]).toMatchObject({ kind: "error", code: "HTTP_500", requestId: "rid-1" });
    expect(typeof store.items[0]!.at).toBe("number");
    expect(store.items[1]!.at).toBeLessThanOrEqual(store.items[0]!.at);
  });

  it("drops oldest past limit", () => {
    const store = useErrorLogStore();
    for (let i = 0; i < ERROR_LOG_LIMIT + 5; i++) {
      store.push({ kind: "error", code: `CODE_${i}`, message: "m" });
    }
    expect(store.items).toHaveLength(ERROR_LOG_LIMIT);
    expect(store.items[ERROR_LOG_LIMIT - 1]!.code).toBe("CODE_5");
    expect(store.items.some(item => item.code === "CODE_0")).toBe(false);
  });

  it("dismiss removes by id, unknown is no-op", () => {
    const store = useErrorLogStore();
    const id = store.push({ kind: "error", code: "X", message: "m" });
    store.push({ kind: "warning", code: "Y", message: "w" });

    store.dismiss(id);
    expect(store.items).toHaveLength(1);
    expect(store.items[0]!.code).toBe("Y");

    store.dismiss("nope");
    expect(store.items).toHaveLength(1);
  });

  it("clear empties all", () => {
    const store = useErrorLogStore();
    store.push({ kind: "error", code: "X", message: "m" });
    store.clear();
    expect(store.items).toHaveLength(0);
  });
});
