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
vi.mock("@/shared/composables/useFeedback", () => ({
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

describe("composables/useStar（星标乐观更新）", () => {
  beforeEach(() => {
    mocks.message.mockReset();
    mocks.notify.mockReset();
  });

  it("乐观翻转：write 未返回前本地已点亮，成功后保持", async () => {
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

  it("成功回执显式带 kind=success，文案随方向取 starred / unstarred", async () => {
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

  it("失败：回滚本地值，且不误发成功回执（错误呈现归 useMutation）", async () => {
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

  it("并发守卫：上一次未落地时忽略新请求（避免本地翻两次、服务端只写一次）", async () => {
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

  it("不同条目并发：两次写入都执行，不因另一行在飞行而被丢弃", async () => {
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

  it("缺省 messages：即使成功也不弹回执", async () => {
    const row: Row = { id: 1 };
    const { toggle } = useStarToggle(makeAccess(async () => undefined));

    await toggle(row);
    expect(row.starred).toBe(true);
    expect(mocks.message).not.toHaveBeenCalled();
  });
});
