/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { ManipulateType } from "dayjs";
import dayjs from "dayjs";
import { describe, expect, it } from "vitest";
import {
  durationNextChangeAt,
  elapsedMsSince,
  formatDate,
  formatDuration,
  formatDurationRange,
  formatExactTime,
  formatRelativeTime,
  relativeNextChangeAt,
  toMillis,
} from "./time";

describe("formatDuration", () => {
  it("empty/negative -> dash, 0ms is valid", () => {
    expect(formatDuration(null)).toBe("—");
    expect(formatDuration(undefined)).toBe("—");
    expect(formatDuration(0)).toBe("0ms");
    expect(formatDuration(-1)).toBe("—");
  });

  it("sub-second shows ms", () => {
    expect(formatDuration(1)).toBe("1ms");
    expect(formatDuration(999)).toBe("999ms");
  });

  it("seconds", () => {
    expect(formatDuration(1000)).toBe("1s");
    expect(formatDuration(30_000)).toBe("30s");
  });

  it("under 1 minute drops seconds, otherwise includes them", () => {
    expect(formatDuration(60_000)).toBe("1m");
    expect(formatDuration(63_000)).toBe("1m3s");
    expect(formatDuration(5 * 60_000 + 3_000)).toBe("5m3s");
  });

  it("hour level includes hour info", () => {
    expect(formatDuration(2 * 3600_000)).toBe("2h");
    expect(formatDuration(2 * 3600_000 + 60_000)).toBe("2h1m");
    expect(formatDuration(7263_000)).toBe("2h1m");
  });

  it("formatDurationRange uses same format", () => {
    expect(formatDurationRange(undefined, "2026-01-01 00:00:01")).toBe("—");
    expect(formatDurationRange("2026-01-01 00:00:00", undefined)).toBe("—");
    expect(formatDurationRange("2026-01-01 00:00:00", "2026-01-01 01:00:05")).toBe("1h");
  });
});

describe("toMillis", () => {
  it("empty/invalid returns 0", () => {
    expect(toMillis(null)).toBe(0);
    expect(toMillis(undefined)).toBe(0);
    expect(toMillis("")).toBe(0);
    expect(toMillis("not-a-date")).toBe(0);
  });

  it("string/number/Date -> milliseconds", () => {
    const iso = "2026-01-01T00:00:00.000Z";
    expect(toMillis(iso)).toBe(Date.parse(iso));
    expect(toMillis(1000)).toBe(1000);
    expect(toMillis(new Date(2000))).toBe(2000);
  });
});

describe("elapsedMsSince", () => {
  it("missing/invalid start returns 0", () => {
    expect(elapsedMsSince(null, 5000)).toBe(0);
    expect(elapsedMsSince("", 5000)).toBe(0);
  });

  it("now - startedAt, never negative", () => {
    const start = "2026-01-01T00:00:00.000Z";
    const later = Date.parse("2026-01-01T00:00:05.000Z");
    expect(elapsedMsSince(start, later)).toBe(5000);
    const earlier = Date.parse("2026-01-01T00:00:05.000Z");
    expect(elapsedMsSince("2026-01-01T00:00:10.000Z", earlier)).toBe(0);
  });
});

describe("formatRelativeTime (relative time buckets)", () => {
  // Pin now to local time so day/week boundaries do not drift by timezone.
  const now = dayjs("2026-03-10T12:00:00").valueOf();
  const ago = (n: number, unit: ManipulateType): string => dayjs(now).subtract(n, unit).format();

  it("under 1 minute -> just now", () => {
    expect(formatRelativeTime(ago(30, "second"), now)).toBe("刚刚");
  });

  it("within 1 hour -> N minutes ago", () => {
    expect(formatRelativeTime(ago(5, "minute"), now)).toBe("5 分钟前");
    expect(formatRelativeTime(ago(59, "minute"), now)).toBe("59 分钟前");
  });

  it("same day over 1 hour -> N hours ago", () => {
    expect(formatRelativeTime(ago(3, "hour"), now)).toBe("3 小时前");
  });

  it("previous day -> yesterday", () => {
    expect(formatRelativeTime(ago(1, "day"), now)).toBe("昨天");
    expect(formatRelativeTime(ago(30, "hour"), now)).toBe("昨天");
  });

  it("within a week -> N days ago", () => {
    expect(formatRelativeTime(ago(3, "day"), now)).toBe("3 天前");
  });

  it("over a week -> absolute date", () => {
    expect(formatRelativeTime(ago(10, "day"), now)).toBe(dayjs(now).subtract(10, "day").format("YYYY-MM-DD"));
  });

  it("empty/invalid returns empty string", () => {
    expect(formatRelativeTime(null)).toBe("");
    expect(formatRelativeTime("not-a-date")).toBe("");
  });
});

describe("durationNextChangeAt (label change time)", () => {
  const start = Date.UTC(2026, 0, 2, 3, 4, 5);

  it("invalid start schedules no timer", () => {
    expect(durationNextChangeAt(null, start)).toBe(Infinity);
    expect(durationNextChangeAt(0, start)).toBe(Infinity);
    expect(durationNextChangeAt("not-a-date", start)).toBe(Infinity);
  });

  it("within an hour changes each second", () => {
    expect(durationNextChangeAt(start, start)).toBe(start + 1_000);
    expect(durationNextChangeAt(start, start + 1_500)).toBe(start + 2_000);
    expect(durationNextChangeAt(start, start + 59_800)).toBe(start + 60_000);
  });

  it("minute boundary at hour mark", () => {
    expect(durationNextChangeAt(start, start + 3_599_500)).toBe(start + 3_600_000);
  });

  it("after an hour changes each minute", () => {
    expect(durationNextChangeAt(start, start + 3_600_500)).toBe(start + 3_660_000);
    expect(durationNextChangeAt(start, start + 7_200_000)).toBe(start + 7_260_000);
  });

  it("result is always in the future", () => {
    for (const elapsed of [0, 999, 1_000, 59_999, 3_600_000, 86_400_000]) {
      const now = start + elapsed;
      expect(durationNextChangeAt(start, now)).toBeGreaterThan(now);
    }
  });
});

describe("relativeNextChangeAt (relative time boundaries)", () => {
  const now = dayjs("2026-01-02T10:00:00").valueOf();
  const minute = 60_000;
  const hour = 3_600_000;
  const midnight = dayjs("2026-01-03T00:00:00").valueOf();

  it("invalid input schedules no timer", () => {
    expect(relativeNextChangeAt(null, now)).toBe(Infinity);
    expect(relativeNextChangeAt("not-a-date", now)).toBe(Infinity);
  });

  it("within a minute -> next minute", () => {
    expect(relativeNextChangeAt(now - 30_000, now)).toBe(now - 30_000 + minute);
  });

  it("within an hour -> next minute tick", () => {
    // "10 minutes ago" becomes "11 minutes ago" at the target time's 11th minute tick.
    expect(relativeNextChangeAt(now - 10 * minute, now)).toBe(now + minute);
  });

  it("same day -> next hour, not past midnight", () => {
    expect(relativeNextChangeAt(now - 2 * hour, now)).toBe(now + hour);
    const late = dayjs("2026-01-02T23:30:00").valueOf();
    expect(relativeNextChangeAt(late - 2 * hour, late)).toBe(midnight);
  });

  it("yesterday / days ago -> changes at midnight", () => {
    expect(relativeNextChangeAt(dayjs("2026-01-01T20:00:00").valueOf(), now)).toBe(midnight);
    expect(relativeNextChangeAt(dayjs("2025-12-30T08:00:00").valueOf(), now)).toBe(midnight);
  });

  it("over a week -> absolute date, no timer", () => {
    expect(relativeNextChangeAt(dayjs("2025-12-20T08:00:00").valueOf(), now)).toBe(Infinity);
  });
});

describe("formatExactTime / formatDate", () => {
  it("uses fixed formats", () => {
    const input = "2026-01-02T03:04:05Z";
    expect(formatExactTime(input)).toBe(dayjs(input).format("YYYY-MM-DD HH:mm:ss"));
    expect(formatDate(input)).toBe(dayjs(input).format("YYYY-MM-DD"));
  });

  it("empty/invalid yields empty string for both", () => {
    expect(formatExactTime(null)).toBe("");
    expect(formatDate(undefined)).toBe("");
    expect(formatDate("not-a-date")).toBe("");
  });
});
