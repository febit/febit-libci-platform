/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { Ref } from "vue";
import { onMounted, watch } from "vue";
import { useMediaQuery } from "@vueuse/core";

/**
 * svg-spinners glyphs animate through SMIL, which the CSS fallback in animations.css cannot reach: freezing the
 * preference means pausing the SVG timeline itself, and a paused glyph keeps its resting frame.
 */
export function useSvgSpinnerMotion(host: Readonly<Ref<HTMLElement | null>>): void {
  const systemReducedMotion = useMediaQuery("(prefers-reduced-motion: reduce)");

  function syncMotion(): void {
    const svg = host.value?.querySelector("svg");
    if (!svg) {
      return;
    }
    if (systemReducedMotion.value) {
      svg.pauseAnimations?.();
    } else {
      svg.unpauseAnimations?.();
    }
  }

  watch(systemReducedMotion, syncMotion);
  onMounted(syncMotion);
}
