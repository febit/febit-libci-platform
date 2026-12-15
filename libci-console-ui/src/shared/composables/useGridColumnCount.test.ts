/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { useGridColumnCount } from "@/shared/composables/useGridColumnCount";
import { describe, expect, it, vi } from "vitest";
import { ref } from "vue";

const mocks = vi.hoisted(() => ({
  observe: undefined as undefined | ((entries: Array<{ contentRect: { width: number } }>) => void),
}));

vi.mock("@vueuse/core", async importOriginal => ({
  ...(await importOriginal<typeof import("@vueuse/core")>()),
  useResizeObserver: (_target: unknown, callback: typeof mocks.observe) => {
    mocks.observe = callback;
    return () => {};
  },
}));

describe("shared/composables/useGridColumnCount", () => {
  it("computes columns from container width, ignores 0 and keeps at least one column", () => {
    const columns = useGridColumnCount(ref<HTMLElement | null>(null), 100, 12);
    expect(columns.value).toBe(1);

    mocks.observe!([{ contentRect: { width: 224 } }]);
    expect(columns.value).toBe(2);

    mocks.observe!([{ contentRect: { width: 0 } }]);
    expect(columns.value).toBe(2);

    mocks.observe!([{ contentRect: { width: 24 } }]);
    expect(columns.value).toBe(1);
  });
});
