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

describe("useDeadlineTick (deadline-based scheduling)", () => {
  beforeEach(() => {
    vi.useFakeTimers();
    vi.setSystemTime(BASE);
  });

  afterEach(() => {
    vi.useRealTimers();
  });

  it("multiple subscribers share one timer, resets to zero when all released", () => {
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

  it("fires only due subscribers, leaves pending clocks untouched", () => {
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

  it("no subscription when disabled, reschedules when enabled, unsubscribes when disabled again", () => {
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

  it("removes a throwing subscriber, keeps scheduling the rest", () => {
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

  it("recalibrates clock on re-enable, ignores stale readings", () => {
    const enabled = ref(true);
    const a = mount({ enabled: () => enabled.value, nextAt: now => now + 1_000 });

    enabled.value = false;
    vi.advanceTimersByTime(5_000);
    expect(a.now.value).toBe(BASE);

    enabled.value = true;
    expect(a.now.value).toBe(BASE + 5_000);

    a.stop();
  });

  it("very long deadlines do not fire immediately (browsers treat >2^31-1ms delay as 0)", () => {
    const far = BASE + 40 * 24 * 3_600_000;
    const a = mount({ nextAt: () => far });
    expect(vi.getTimerCount()).toBe(1);

    vi.advanceTimersByTime(1_000);
    expect(a.now.value).toBe(BASE);

    a.stop();
  });

  it("state churn reschedules once, clock stops at deadline", () => {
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
