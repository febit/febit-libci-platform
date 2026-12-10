/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import dayjs from "dayjs";
import i18n from "@/shared/i18n";

export type TimeInput = string | number | Date | null | undefined;

// The label thresholds and the next-change tick must use the same boundaries; each drives the other's refresh.
const SECOND_MS = 1_000;
const MINUTE_MS = 60 * SECOND_MS;
const HOUR_MS = 60 * MINUTE_MS;
const RECENT_DAYS = 7;

function toDayjs(input: TimeInput): dayjs.Dayjs | null {
  if (input == null) {
    return null;
  }
  const time = dayjs(input);
  return time.isValid() ? time : null;
}

export function formatExactTime(input: TimeInput): string {
  const time = toDayjs(input);
  if (time == null) {
    return "";
  }
  return time.format("YYYY-MM-DD HH:mm:ss");
}

export function formatDate(input: TimeInput): string {
  const time = toDayjs(input);
  if (time == null) {
    return "";
  }
  return time.format("YYYY-MM-DD");
}

export function formatRelativeTime(input: TimeInput, now: number = Date.now()): string {
  const target = toDayjs(input);
  if (target == null) {
    return "";
  }
  const nowAt = dayjs(now);
  const diffMinutes = nowAt.diff(target, "minute");
  if (diffMinutes < 1) {
    return i18n.global.t("cmp.time.justNow");
  }
  if (diffMinutes < 60) {
    return i18n.global.t("cmp.time.minutesAgo", diffMinutes);
  }
  if (nowAt.isSame(target, "day")) {
    return i18n.global.t("cmp.time.hoursAgo", nowAt.diff(target, "hour"));
  }
  if (nowAt.subtract(1, "day").isSame(target, "day")) {
    return i18n.global.t("cmp.time.yesterday");
  }
  const diffDays = nowAt.diff(target, "day");
  if (diffDays < RECENT_DAYS) {
    return i18n.global.t("cmp.time.daysAgo", diffDays);
  }
  return formatDate(input);
}

/**
 * When {@link formatRelativeTime} next changes: the next minute, hour, or local midnight boundary, whichever the label
 * is currently counting. Returns {@code Infinity} once the label is an absolute date, which never changes.
 */
export function relativeNextChangeAt(input: TimeInput, nowMs: number): number {
  const target = toMillis(input);
  if (target <= 0) {
    return Infinity;
  }
  const now = dayjs(nowMs);
  const at = dayjs(target);
  const diffMinutes = now.diff(at, "minute");
  if (diffMinutes < 1) {
    return target + MINUTE_MS;
  }
  if (diffMinutes < HOUR_MS / MINUTE_MS) {
    return target + (diffMinutes + 1) * MINUTE_MS;
  }
  if (now.diff(at, "day") >= RECENT_DAYS) {
    return Infinity;
  }
  const nextMidnight = now.add(1, "day").startOf("day").valueOf();
  if (!now.isSame(at, "day")) {
    return nextMidnight;
  }
  return Math.min(target + (now.diff(at, "hour") + 1) * HOUR_MS, nextMidnight);
}

export function formatRelativeHint(input: TimeInput, now: number = Date.now()): string {
  if (elapsedMsSince(input, now) <= 0) {
    return "";
  }
  const relative = formatRelativeTime(input, now);
  return relative === formatDate(input) ? "" : relative;
}

export function toMillis(input: string | number | Date | null | undefined): number {
  if (input == null) {
    return 0;
  }
  const millis = input instanceof Date ? input.getTime() : new Date(input).getTime();
  return Number.isNaN(millis) ? 0 : millis;
}

export function elapsedMsSince(startedAt: string | number | Date | null | undefined, now: number = Date.now()): number {
  const start = toMillis(startedAt);
  if (start <= 0) {
    return 0;
  }
  return Math.max(0, now - start);
}

export function formatDuration(ms: number | null | undefined): string {
  // 0ms is a real duration (an instant step), distinct from "unknown".
  if (ms == null || ms < 0) {
    return "—";
  }
  if (ms < SECOND_MS) {
    return `${ms}ms`;
  }
  const totalSeconds = Math.floor(ms / SECOND_MS);
  const hours = Math.floor(totalSeconds / (HOUR_MS / SECOND_MS));
  const minutes = Math.floor((totalSeconds % (HOUR_MS / SECOND_MS)) / (MINUTE_MS / SECOND_MS));
  const seconds = totalSeconds % (MINUTE_MS / SECOND_MS);
  if (hours > 0) {
    return minutes > 0 ? `${hours}h${minutes}m` : `${hours}h`;
  }
  if (minutes > 0) {
    return seconds > 0 ? `${minutes}m${seconds}s` : `${minutes}m`;
  }
  return `${seconds}s`;
}

/**
 * When {@link formatDuration} next changes for a running elapsed time: every second below an hour, every minute after.
 *
 * <p>A finished attempt stops arming entirely. Returns {@code Infinity} when the start cannot be parsed, so no timer
 * is scheduled.
 */
export function durationNextChangeAt(startedAt: TimeInput, nowMs: number): number {
  const start = toMillis(startedAt);
  if (start <= 0) {
    return Infinity;
  }
  const elapsed = Math.max(0, nowMs - start);
  const step = elapsed < HOUR_MS ? SECOND_MS : MINUTE_MS;
  return start + (Math.floor(elapsed / step) + 1) * step;
}

export function formatDurationRange(startedAt?: TimeInput, completedAt?: TimeInput): string {
  const start = toDayjs(startedAt);
  if (start == null) {
    return "—";
  }
  const end = toDayjs(completedAt);
  if (end == null) {
    return "—";
  }
  return formatDuration(end.diff(start));
}
