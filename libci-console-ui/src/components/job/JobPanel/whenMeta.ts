/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import IconLucideBan from "~icons/lucide/ban";
import IconLucideCheckCircle from "~icons/lucide/circle-check";
import IconLucideClock from "~icons/lucide/clock";
import IconLucideHand from "~icons/lucide/hand";
import IconLucideXCircle from "~icons/lucide/circle-x";

const WHEN_ICON: Record<string, unknown> = {
  on_success: IconLucideCheckCircle,
  on_failure: IconLucideXCircle,
  always: IconLucideCheckCircle,
  manual: IconLucideHand,
  delayed: IconLucideClock,
  never: IconLucideBan,
};

/** Trigger → icon; missing or unknown triggers fall back to the success icon. */
export function whenIcon(when: unknown): unknown {
  const key = typeof when === "string" ? when : "";
  return WHEN_ICON[key] ?? IconLucideCheckCircle;
}
