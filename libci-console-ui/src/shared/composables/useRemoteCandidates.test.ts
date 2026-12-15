/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { useRemoteCandidates } from "@/shared/composables/useRemoteCandidates";
import { flushPromises } from "@vue/test-utils";
import { describe, expect, it, vi } from "vitest";
import { effectScope } from "vue";

const mocks = vi.hoisted(() => ({ notify: vi.fn() }));

vi.mock("@/shared/composables/useFeedback", async importOriginal => ({
  ...(await importOriginal<typeof import("@/shared/composables/useFeedback")>()),
  useFeedback: () => ({ message: vi.fn(), notify: mocks.notify, modal: vi.fn() }),
}));

describe("shared/composables/useRemoteCandidates", () => {
  it("searches only on first open; no refetch after success, refetches on query change", async () => {
    const run = vi.fn(async (query: string) => (query ? [`row-${query}`] : ["row"]));
    const scope = effectScope();
    let api!: ReturnType<typeof useRemoteCandidates<string>>;
    scope.run(() => {
      api = useRemoteCandidates({ run });
    });

    expect(run).not.toHaveBeenCalled();
    expect(api.rows.value).toEqual([]);

    api.onShow(false);
    expect(run).not.toHaveBeenCalled();

    api.onShow(true);
    await flushPromises();
    expect(run).toHaveBeenCalledTimes(1);
    expect(run).toHaveBeenCalledWith("");
    expect(api.rows.value).toEqual(["row"]);

    api.onShow(true);
    await flushPromises();
    expect(run).toHaveBeenCalledTimes(1);

    api.onSearch("next");
    await flushPromises();
    expect(run).toHaveBeenLastCalledWith("next");
    expect(api.keyword.value).toBe("next");
    expect(api.rows.value).toEqual(["row-next"]);
    scope.stop();
  });

  it("first search failure does not lock the list: reopening retries", async () => {
    const run = vi.fn(async (): Promise<string[]> => {
      throw new Error("boom");
    });
    const scope = effectScope();
    let api!: ReturnType<typeof useRemoteCandidates<string>>;
    scope.run(() => {
      api = useRemoteCandidates({ run });
    });

    api.onShow(true);
    await flushPromises();
    expect(api.rows.value).toEqual([]);

    api.onShow(true);
    await flushPromises();
    expect(run).toHaveBeenCalledTimes(2);
    scope.stop();
  });
});
