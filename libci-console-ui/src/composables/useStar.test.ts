/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { StarAccess } from "@/composables/useStar";
import { useStarToggle } from "@/composables/useStar";
import { beforeEach, describe, expect, it, vi } from "vitest";

const mocks = vi.hoisted(() => ({
  message: vi.fn(),
  notify: vi.fn(),
  t: vi.fn((key: string) => key),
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
  id: number;
  starred?: boolean;
}

/** Minimal testable target: starred lives on a plain object and write is injected per test. */
function makeAccess(write: StarAccess<Row>["write"]): StarAccess<Row> {
  return {
    starred: r => !!r.starred,
    setStarred: (r, v) => {
      r.starred = v;
    },
    write,
  };
}

const MESSAGES = { starred: "feedback.starred", unstarred: "feedback.unstarred" };

/** Build a pending write that can be released manually, to observe the intermediate state before it lands. */
function deferred() {
  let release!: () => void;
  const pending = new Promise<void>(resolve => {
    release = resolve;
  });
  return { pending, release };
}

describe("composables/useStar (optimistic star updates)", () => {
  beforeEach(() => {
    mocks.message.mockReset();
    mocks.notify.mockReset();
  });

  it("optimistic flip lights up locally before write returns and keeps it on success", async () => {
    const { pending, release } = deferred();
    const row: Row = { id: 1 };
    const { toggle } = useStarToggle(
      makeAccess(async () => pending),
      { messages: MESSAGES },
    );

    const done = toggle(row);
    expect(row.starred).toBe(true);

    release();
    await done;
    expect(row.starred).toBe(true);
  });

  it("success toast sets kind=success with starred / unstarred text by direction", async () => {
    const row: Row = { id: 1 };
    const { toggle } = useStarToggle(
      makeAccess(async () => undefined),
      { messages: MESSAGES },
    );

    await toggle(row);
    expect(mocks.message).toHaveBeenCalledWith({ kind: "success", message: "feedback.starred" });

    mocks.message.mockClear();
    await toggle(row);
    expect(row.starred).toBe(false);
    expect(mocks.message).toHaveBeenCalledWith({ kind: "success", message: "feedback.unstarred" });
  });

  it("failure rolls back local value without success toast", async () => {
    const row: Row = { id: 1 };
    const { toggle } = useStarToggle(
      makeAccess(async () => {
        throw new Error("boom");
      }),
      { messages: MESSAGES },
    );

    await toggle(row);
    expect(row.starred).toBe(false);
    expect(mocks.message).not.toHaveBeenCalled();
  });

  it("concurrency guard ignores new requests while previous is in flight", async () => {
    const { pending, release } = deferred();
    const writes: boolean[] = [];
    const row: Row = { id: 1 };
    const { toggle } = useStarToggle(
      makeAccess(async (_row, next) => {
        writes.push(next);
        await pending;
      }),
      { messages: MESSAGES },
    );

    const first = toggle(row);
    await toggle(row); // click while pending ⇒ ignored
    release();
    await first;

    expect(writes).toEqual([true]);
    expect(row.starred).toBe(true);
  });

  it("concurrent different items both write without dropping either", async () => {
    const { pending, release } = deferred();
    const writes: number[] = [];
    const first: Row = { id: 1 };
    const second: Row = { id: 2 };
    const { toggle } = useStarToggle(
      makeAccess(async (row: Row) => {
        writes.push(row.id);
        await pending;
      }),
      { messages: MESSAGES },
    );

    const a = toggle(first);
    const b = toggle(second);
    release();
    await Promise.all([a, b]);

    expect(writes).toEqual([1, 2]);
    expect(first.starred).toBe(true);
    expect(second.starred).toBe(true);
  });

  it("missing messages shows no toast even on success", async () => {
    const row: Row = { id: 1 };
    const { toggle } = useStarToggle(makeAccess(async () => undefined));

    await toggle(row);
    expect(row.starred).toBe(true);
    expect(mocks.message).not.toHaveBeenCalled();
  });
});
