/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { Directive, DirectiveBinding, WatchStopHandle } from "vue";
import { watch } from "vue";

import { useAccessStore } from "@/stores/access";

type AccessCode = string | string[];

function computeAllowed(binding: DirectiveBinding<AccessCode>): boolean {
  const { value, modifiers } = binding;
  const can = (code: string): boolean => useAccessStore().can(code);

  let allowed: boolean;
  if (Array.isArray(value)) {
    allowed = modifiers.any ? value.some(can) : value.every(can);
  } else {
    allowed = can(value);
  }
  return modifiers.not ? !allowed : allowed;
}

interface VCanCtx {
  binding: DirectiveBinding<AccessCode>;
  stop: WatchStopHandle;
}

// Keyed by element in a WeakMap: no custom property is written onto the DOM node.
const contexts = new WeakMap<HTMLElement, VCanCtx>();

export const vCan: Directive<HTMLElement, AccessCode> = {
  mounted(el, binding) {
    const ctx: VCanCtx = {
      binding,
      stop: () => {},
    };
    ctx.stop = watch(
      () => computeAllowed(ctx.binding),
      allowed => {
        el.style.display = allowed ? "" : "none";
      },
      { immediate: true },
    );
    contexts.set(el, ctx);
  },
  updated(el, binding) {
    const ctx = contexts.get(el);
    if (!ctx) {
      return;
    }
    ctx.binding = binding;
    el.style.display = computeAllowed(binding) ? "" : "none";
  },
  unmounted(el) {
    contexts.get(el)?.stop();
    contexts.delete(el);
  },
};
