/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { PinnedRowsOptions } from "@/shared/composables/usePinnedRows";
import { usePinnedRows } from "@/shared/composables/usePinnedRows";
import { beforeEach, describe, expect, it, vi } from "vitest";

const mocks = vi.hoisted(() => ({
  message: vi.fn(),
  notify: vi.fn(),
  t: vi.fn((key: string, _params?: Record<string, unknown>) => key),
}));

// Mock only useI18n and keep the real exports: useMutation → normalizeError → shared/i18n needs a working createI18n.
vi.mock("vue-i18n", async importOriginal => ({
  ...(await importOriginal<typeof import("vue-i18n")>()),
  useI18n: () => ({ t: mocks.t }),
}));
vi.mock("@/shared/composables/useFeedback", async importOriginal => ({
  ...(await importOriginal<typeof import("@/shared/composables/useFeedback")>()),
  useFeedback: () => ({ message: mocks.message, notify: mocks.notify }),
}));

interface Row {
  id?: string | null;
  name: string;
}

const MESSAGES = {
  pin: "messages.pin",
  unpin: "messages.unpin",
  pinLimit: "messages.pinLimit",
  pinFailed: "messages.pinFailed",
  reorderFailed: "messages.reorderFailed",
};

function makeOptions<T extends { id?: string | null } = Row, C = void>(
  over: Partial<PinnedRowsOptions<T, C>> = {},
): PinnedRowsOptions<T, C> {
  return {
    limit: 3,
    list: async () => [],
    write: async () => undefined,
    messages: MESSAGES,
    ...over,
  };
}

function idsOf(pinned: { rows: { value: Row[] } }): (string | null | undefined)[] {
  return pinned.rows.value.map(r => r.id);
}

describe("shared/composables/usePinnedRows (optimistic pinned-row writes)", () => {
  beforeEach(() => {
    mocks.message.mockReset();
    mocks.notify.mockReset();
  });

  it("load: writes rows, resets loading around the call", async () => {
    const pinned = usePinnedRows(makeOptions({ list: async () => [{ id: "a", name: "A" }] }));

    const done = pinned.load();
    expect(pinned.loading.value).toBe(true);

    await done;
    expect(pinned.loading.value).toBe(false);
    expect(idsOf(pinned)).toEqual(["a"]);
    expect(pinned.isPinned("a")).toBe(true);
    expect(pinned.isPinned(null)).toBe(false);
  });

  it("load failure: throws (not swallowed) and still resets loading", async () => {
    const pinned = usePinnedRows(
      makeOptions({
        list: async () => {
          throw new Error("boom");
        },
      }),
    );

    await expect(pinned.load()).rejects.toThrow("boom");
    expect(pinned.loading.value).toBe(false);
  });

  it("pin: submits full optimistic id list (not an inverted delta)", async () => {
    const write = vi.fn(async () => undefined);
    const pinned = usePinnedRows(makeOptions({ list: async () => [{ id: "a", name: "A" }], write }));
    await pinned.load();

    await pinned.togglePin({ id: "b", name: "B" });

    expect(write).toHaveBeenCalledWith(["a", "b"], undefined);
    expect(pinned.isPinned("b")).toBe(true);
  });

  it("unpin: submits full list without the item", async () => {
    const write = vi.fn(async () => undefined);
    const pinned = usePinnedRows(
      makeOptions({
        list: async () => [
          { id: "a", name: "A" },
          { id: "b", name: "B" },
        ],
        write,
      }),
    );
    await pinned.load();

    await pinned.togglePin({ id: "a", name: "A" });

    expect(write).toHaveBeenCalledWith(["b"], undefined);
    expect(pinned.isPinned("a")).toBe(false);
  });

  it("limit guard: at limit, notifies and aborts, no submit, list unchanged", async () => {
    const write = vi.fn(async () => undefined);
    const pinned = usePinnedRows(makeOptions({ limit: 1, list: async () => [{ id: "a", name: "A" }], write }));
    await pinned.load();

    await pinned.togglePin({ id: "b", name: "B" });

    expect(write).not.toHaveBeenCalled();
    expect(mocks.notify).toHaveBeenCalledWith({ kind: "warning", message: "messages.pinLimit" });
    expect(idsOf(pinned)).toEqual(["a"]);
  });

  it("write failure: error ack + refetch from server, no success ack", async () => {
    const list = vi.fn(async () => [{ id: "a", name: "A" }]);
    const pinned = usePinnedRows(
      makeOptions({
        list,
        write: async () => {
          throw new Error("boom");
        },
      }),
    );
    await pinned.load();
    list.mockClear();

    await pinned.togglePin({ id: "b", name: "B" });

    expect(idsOf(pinned)).toEqual(["a"]);
    expect(list).toHaveBeenCalled();
    expect(mocks.notify).toHaveBeenCalledWith(
      expect.objectContaining({ kind: "error", message: "messages.pinFailed" }),
    );
    expect(mocks.message).not.toHaveBeenCalled();
  });

  it("queued writes: each uses captured ids and ctx, not execution-time scope", async () => {
    const calls: [string, string[]][] = [];
    const write = vi.fn(async (ids: (string | number)[], ctx: string) => {
      calls.push([ctx, ids as string[]]);
    });
    const pinned = usePinnedRows<Row, string>(makeOptions<Row, string>({ list: async () => [], write }));
    await pinned.load("A");

    await Promise.all([pinned.togglePin({ id: "a", name: "A" }, "A"), pinned.togglePin({ id: "b", name: "B" }, "B")]);

    expect(calls).toEqual([
      ["A", ["a"]],
      ["B", ["a", "b"]],
    ]);
  });

  it("two queued writes: each acks its own result (first failure does not mask second success)", async () => {
    const write = vi.fn().mockRejectedValueOnce(new Error("boom")).mockResolvedValue(undefined);
    const pinned = usePinnedRows(makeOptions({ write }));

    await Promise.all([pinned.togglePin({ id: "a", name: "A" }), pinned.togglePin({ id: "b", name: "B" })]);

    expect(write).toHaveBeenCalledTimes(2);
    expect(mocks.notify).toHaveBeenCalledWith(
      expect.objectContaining({ kind: "error", message: "messages.pinFailed" }),
    );
    expect(mocks.message).toHaveBeenCalledWith({ kind: "success", message: "messages.pin" });
  });

  it("success ack: pin / unpin use their own completion text, kind=success", async () => {
    const pinned = usePinnedRows(makeOptions());

    await pinned.togglePin({ id: "a", name: "A" });
    expect(mocks.message).toHaveBeenCalledWith({ kind: "success", message: "messages.pin" });

    mocks.message.mockClear();
    await pinned.togglePin({ id: "a", name: "A" });
    expect(mocks.message).toHaveBeenCalledWith({ kind: "success", message: "messages.unpin" });
  });

  it("missing id: no write, list unchanged", async () => {
    const write = vi.fn(async () => undefined);
    const pinned = usePinnedRows(makeOptions({ write }));

    await pinned.togglePin({ id: null, name: "X" });

    expect(write).not.toHaveBeenCalled();
    expect(pinned.rows.value).toHaveLength(0);
  });

  it("reorder: rearranges in given order and submits clean list", async () => {
    const write = vi.fn(async () => undefined);
    const pinned = usePinnedRows(
      makeOptions({
        list: async () => [
          { id: "a", name: "A" },
          { id: "b", name: "B" },
        ],
        write,
      }),
    );
    await pinned.load();

    await pinned.reorder(["b", "a"]);

    expect(idsOf(pinned)).toEqual(["b", "a"]);
    expect(write).toHaveBeenCalledWith(["b", "a"], undefined);
  });

  it("reorder failure: error ack + refetch (back to server order)", async () => {
    const list = vi.fn(async () => [
      { id: "a", name: "A" },
      { id: "b", name: "B" },
    ]);
    const pinned = usePinnedRows(
      makeOptions({
        list,
        write: async () => {
          throw new Error("boom");
        },
      }),
    );
    await pinned.load();
    list.mockClear();

    await pinned.reorder(["b", "a"]);

    expect(mocks.notify).toHaveBeenCalledWith(
      expect.objectContaining({ kind: "error", message: "messages.reorderFailed" }),
    );
    expect(list).toHaveBeenCalled();
    expect(idsOf(pinned)).toEqual(["a", "b"]);
  });
  it("concurrent load: earlier response must not overwrite later result", async () => {
    const resolvers: Array<(rows: Row[]) => void> = [];
    const pinned = usePinnedRows<Row>({
      ...makeOptions(),
      list: () =>
        new Promise<Row[]>(resolve => {
          resolvers.push(resolve);
        }),
    });

    const first = pinned.load();
    const second = pinned.load();
    expect(resolvers).toHaveLength(2);

    const resolveFirst = resolvers[0]!;
    const resolveSecond = resolvers[1]!;

    resolveSecond([{ id: "new", name: "new" }]);
    await second;
    expect(idsOf(pinned)).toEqual(["new"]);

    // The earlier request resolves last: it must be discarded.
    resolveFirst([{ id: "old", name: "old" }]);
    await first;
    expect(idsOf(pinned)).toEqual(["new"]);
  });
});
