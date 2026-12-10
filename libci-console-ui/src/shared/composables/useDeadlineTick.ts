/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { MaybeRefOrGetter, Ref } from "vue";
import { onScopeDispose, readonly, ref, toValue, watchEffect } from "vue";
import { logger } from "@/shared/utils/logger";

interface Subscription {
  at: number;
  fire: (nowMs: number) => void;
}

const subscriptions = new Set<Subscription>();
let timer: ReturnType<typeof setTimeout> | undefined;
let armedAt = Infinity;

/** Above this a browser fires the timeout immediately, which would turn a long deadline into a spin. */
const MAX_TIMER_DELAY = 2_147_483_647;

/** One timer for the whole app, armed to the earliest deadline instead of a fixed rate. */
function arm(): void {
  let next = Infinity;
  for (const sub of subscriptions) {
    if (sub.at < next) {
      next = sub.at;
    }
  }
  if (next === armedAt) {
    return;
  }
  if (timer != null) {
    clearTimeout(timer);
  }
  timer = undefined;
  armedAt = next;
  if (next === Infinity) {
    return;
  }
  // Delayed timers (hidden tab, busy main thread) fire late: `fire` re-reads the clock, so lateness self-corrects.
  timer = setTimeout(fire, Math.min(Math.max(0, next - Date.now()), MAX_TIMER_DELAY));
}

function fire(): void {
  timer = undefined;
  armedAt = Infinity;
  const nowMs = Date.now();
  // Snapshot: a subscriber may unsubscribe while its own callback runs.
  for (const sub of Array.from(subscriptions)) {
    if (sub.at > nowMs) {
      continue;
    }
    try {
      sub.fire(nowMs);
    } catch (e) {
      // One broken subscriber must not stall the queue for everyone else.
      subscriptions.delete(sub);
      logger.error("deadline-tick", "Subscriber callback threw", e);
    }
  }
  arm();
}

export interface DeadlineTickOptions {
  /** Must return the next timestamp at which the caller's rendered text changes. */
  nextAt: (nowMs: number) => number;
  /** The subscription is dropped while this is false, so an idle row arms no timer at all. */
  enabled?: MaybeRefOrGetter<boolean>;
}

/**
 * A clock that only moves when the caller's text would change.
 *
 * <p>Deadlines are exact (see {@link durationNextChangeAt}), so a running row ticks when its label does, and a finished
 * row costs nothing.
 */
export function useDeadlineTick(options: DeadlineTickOptions): Readonly<Ref<number>> {
  const now = ref(Date.now());
  const sub: Subscription = {
    at: Infinity,
    fire: nowMs => {
      now.value = nowMs;
      sub.at = Math.max(nowMs + 1, options.nextAt(nowMs));
    },
  };

  // Tracks `enabled` and any reactive state `nextAt` reads, so a status change re-arms instead of waiting out the old
  // deadline.
  watchEffect(
    () => {
      if (options.enabled !== undefined && !toValue(options.enabled)) {
        subscriptions.delete(sub);
        arm();
        return;
      }
      // Re-calibrate on every (re)arm: a subscription paused while the data changed must not keep its stale reading.
      const nowMs = Date.now();
      now.value = nowMs;
      try {
        sub.at = Math.max(nowMs + 1, options.nextAt(nowMs));
      } catch (e) {
        // Same isolation as the tick path: a broken deadline must not break the owning component's flush.
        subscriptions.delete(sub);
        arm();
        logger.error("deadline-tick", "nextAt threw while re-arming", e);
        return;
      }
      subscriptions.add(sub);
      arm();
    },
    { flush: "sync" },
  );

  onScopeDispose(() => {
    subscriptions.delete(sub);
    arm();
  });

  return readonly(now);
}
