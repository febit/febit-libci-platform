/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { beforeEach, describe, expect, it, vi } from "vitest";
import { DashboardPinsApi } from "@/api";
import { usePinsStore } from "@/stores/pins";
import { setupPinia } from "@/test-utils/pinia";

vi.mock("@/api", async importOriginal => {
  const actual = await importOriginal<typeof import("@/api")>();
  return { ...actual, DashboardPinsApi: { ...actual.DashboardPinsApi, list: vi.fn(), set: vi.fn() } };
});
vi.mock("@/shared/composables/useFeedback", async importOriginal => ({
  ...(await importOriginal<typeof import("@/shared/composables/useFeedback")>()),
  useFeedback: () => ({ message: vi.fn(), notify: vi.fn() }),
}));

const list = vi.mocked(DashboardPinsApi.list);

describe("stores/pins (dashboard pins loading)", () => {
  beforeEach(() => {
    setupPinia();
    list.mockReset();
  });

  it("ensureLoaded fetches once on success", async () => {
    list.mockResolvedValue([]);
    const pins = usePinsStore();

    await pins.ensureLoaded();
    await pins.ensureLoaded();

    expect(list).toHaveBeenCalledTimes(1);
    expect(pins.loadError).toBeNull();
  });

  it("ensureLoaded records error and allows retry", async () => {
    list.mockRejectedValueOnce(new Error("boom"));
    const pins = usePinsStore();

    await pins.ensureLoaded();
    expect(list).toHaveBeenCalledTimes(1);
    expect(pins.loadError).not.toBeNull();

    list.mockResolvedValueOnce([]);
    await pins.ensureLoaded();
    expect(list).toHaveBeenCalledTimes(2);
    expect(pins.loadError).toBeNull();
  });
});
