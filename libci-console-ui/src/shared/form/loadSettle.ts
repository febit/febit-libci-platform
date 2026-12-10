/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
/** Must settle a frame + macrotask, not a nextTick microtask: inputs normalize during render, earlier settles read as a user edit. */
export interface LoadSettle {
  readonly active: boolean;

  arm: () => void;

  schedule: (resnap: boolean, onSettled?: () => void) => void;
}

export function createLoadSettle(onSettle: () => void): LoadSettle {
  let token = 0;
  let resnap = true;
  let after: (() => void) | undefined;
  let active = false;

  function defer(fn: () => void): void {
    if (typeof requestAnimationFrame === "function") {
      requestAnimationFrame(() => setTimeout(fn, 0));
    } else {
      setTimeout(fn, 0);
    }
  }

  function arm(): void {
    const at = ++token;
    defer(() => {
      if (at !== token) {
        return;
      }
      active = false;
      if (resnap) {
        onSettle();
      }
      const settled = after;
      after = undefined;
      settled?.();
    });
  }

  return {
    get active() {
      return active;
    },
    arm,
    schedule(withResnap: boolean, onSettled?: () => void): void {
      active = true;
      resnap = withResnap;
      after = onSettled;
      arm();
    },
  };
}
