/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { Ref } from "vue";
import { effectScope, ref } from "vue";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { useDeadlineTick } from "./useDeadlineTick";

const BASE = Date.UTC(2026, 0, 2, 3, 4, 5);

function mount(options: { nextAt: (nowMs: number) => number; enabled?: () => boolean }): {
  now: Readonly<Ref<number>>;
  stop: () => void;
} {
  const scope = effectScope();
  let now!: Readonly<Ref<number>>;
  scope.run(() => {
    now = useDeadlineTick(options);
  });
  return { now, stop: () => scope.stop() };
}

describe("useDeadlineTick（按截止时间调度）", () => {
  beforeEach(() => {
    vi.useFakeTimers();
    vi.setSystemTime(BASE);
  });

  afterEach(() => {
    vi.useRealTimers();
  });

  it("多个订阅者只占一个定时器，全部释放后归零", () => {
    const a = mount({ nextAt: now => now + 1_000 });
    const b = mount({ nextAt: now => now + 5_000 });
    const c = mount({ nextAt: now => now + 1_000 });
    expect(vi.getTimerCount()).toBe(1);

    a.stop();
    expect(vi.getTimerCount()).toBe(1);

    b.stop();
    c.stop();
    expect(vi.getTimerCount()).toBe(0);
  });

  it("到点只唤醒自己的订阅者，未到期的时钟不动", () => {
    const a = mount({ nextAt: now => now + 1_000 });
    const b = mount({ nextAt: now => now + 5_000 });
    expect(a.now.value).toBe(BASE);
    expect(b.now.value).toBe(BASE);

    vi.advanceTimersByTime(1_000);
    expect(a.now.value).toBe(BASE + 1_000);
    expect(b.now.value).toBe(BASE);

    vi.advanceTimersByTime(4_000);
    expect(b.now.value).toBe(BASE + 5_000);

    a.stop();
    b.stop();
  });

  it("enabled 为假时不订阅，翻真后重新排期，翻假后立即注销", () => {
    const enabled = ref(false);
    const a = mount({ enabled: () => enabled.value, nextAt: now => now + 1_000 });
    expect(vi.getTimerCount()).toBe(0);

    enabled.value = true;
    expect(vi.getTimerCount()).toBe(1);
    vi.advanceTimersByTime(1_000);
    expect(a.now.value).toBe(BASE + 1_000);

    enabled.value = false;
    expect(vi.getTimerCount()).toBe(0);
    vi.advanceTimersByTime(5_000);
    expect(a.now.value).toBe(BASE + 1_000);

    a.stop();
  });

  it("单个订阅者抛错被摘除，其余照常调度", () => {
    let calls = 0;
    const scope = effectScope();
    let bad!: Readonly<Ref<number>>;
    let good!: Readonly<Ref<number>>;
    scope.run(() => {
      bad = useDeadlineTick({
        nextAt: now => {
          calls += 1;
          if (calls > 1) {
            throw new Error("boom");
          }
          return now + 1_000;
        },
      });
      good = useDeadlineTick({ nextAt: now => now + 1_000 });
    });
    expect(vi.getTimerCount()).toBe(1);

    vi.advanceTimersByTime(1_000);
    expect(good.value).toBe(BASE + 1_000);

    // The broken subscriber was removed; the queue keeps running.
    vi.advanceTimersByTime(1_000);
    expect(good.value).toBe(BASE + 2_000);
    expect(bad.value).toBe(BASE + 1_000);
    expect(vi.getTimerCount()).toBe(1);

    scope.stop();
    expect(vi.getTimerCount()).toBe(0);
  });

  it("重新启用时立刻校准时钟，不沿用停用期间的旧读数", () => {
    const enabled = ref(true);
    const a = mount({ enabled: () => enabled.value, nextAt: now => now + 1_000 });

    enabled.value = false;
    vi.advanceTimersByTime(5_000);
    expect(a.now.value).toBe(BASE);

    enabled.value = true;
    expect(a.now.value).toBe(BASE + 5_000);

    a.stop();
  });

  it("超长截止时间不会立即触发（浏览器对超过 2^31-1ms 的延时按 0 处理）", () => {
    const far = BASE + 40 * 24 * 3_600_000;
    const a = mount({ nextAt: () => far });
    expect(vi.getTimerCount()).toBe(1);

    vi.advanceTimersByTime(1_000);
    expect(a.now.value).toBe(BASE);

    a.stop();
  });

  it("状态抖动只重排一次，时钟只停在到期点", () => {
    const enabled = ref(true);
    const a = mount({ enabled: () => enabled.value, nextAt: now => now + 1_000 });
    // Toggle back and forth: rescheduling must not stack timers.
    enabled.value = false;
    enabled.value = true;
    expect(vi.getTimerCount()).toBe(1);

    // The clock advances only at deadlines, never emitting intermediate values: after 2.5s it stays on the last whole second.
    vi.advanceTimersByTime(2_500);
    expect(a.now.value).toBe(BASE + 2_000);

    a.stop();
  });
});
