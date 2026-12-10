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
vi.mock("@/shared/composables/useFeedback", () => ({
  useFeedback: () => ({ message: vi.fn(), notify: vi.fn() }),
}));

const list = vi.mocked(DashboardPinsApi.list);

describe("stores/pins（首页置顶装载）", () => {
  beforeEach(() => {
    setupPinia();
    list.mockReset();
  });

  it("ensureLoaded：成功后只拉一次", async () => {
    list.mockResolvedValue([]);
    const pins = usePinsStore();

    await pins.ensureLoaded();
    await pins.ensureLoaded();

    expect(list).toHaveBeenCalledTimes(1);
    expect(pins.loadError).toBeNull();
  });

  it("ensureLoaded：失败记录错误且不记为已装载，下次可重试", async () => {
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
