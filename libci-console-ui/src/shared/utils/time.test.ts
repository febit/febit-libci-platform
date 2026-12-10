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
  it("空/负值返回 —，0ms 是合法耗时", () => {
    expect(formatDuration(null)).toBe("—");
    expect(formatDuration(undefined)).toBe("—");
    expect(formatDuration(0)).toBe("0ms");
    expect(formatDuration(-1)).toBe("—");
  });

  it("亚秒显示 ms", () => {
    expect(formatDuration(1)).toBe("1ms");
    expect(formatDuration(999)).toBe("999ms");
  });

  it("秒级", () => {
    expect(formatDuration(1000)).toBe("1s");
    expect(formatDuration(30_000)).toBe("30s");
  });

  it("分级：不足 1 分钟舍去秒，否则带秒", () => {
    expect(formatDuration(60_000)).toBe("1m");
    expect(formatDuration(63_000)).toBe("1m3s");
    expect(formatDuration(5 * 60_000 + 3_000)).toBe("5m3s");
  });

  it("小时级：补齐原封顶到分钟丢失的小时信息", () => {
    expect(formatDuration(2 * 3600_000)).toBe("2h");
    expect(formatDuration(2 * 3600_000 + 60_000)).toBe("2h1m");
    expect(formatDuration(7263_000)).toBe("2h1m");
  });

  it("formatDurationRange 复用统一格式", () => {
    expect(formatDurationRange(undefined, "2026-01-01 00:00:01")).toBe("—");
    expect(formatDurationRange("2026-01-01 00:00:00", undefined)).toBe("—");
    expect(formatDurationRange("2026-01-01 00:00:00", "2026-01-01 01:00:05")).toBe("1h");
  });
});

describe("toMillis", () => {
  it("空/非法返回 0", () => {
    expect(toMillis(null)).toBe(0);
    expect(toMillis(undefined)).toBe(0);
    expect(toMillis("")).toBe(0);
    expect(toMillis("not-a-date")).toBe(0);
  });

  it("字符串/数字/Date → 毫秒", () => {
    const iso = "2026-01-01T00:00:00.000Z";
    expect(toMillis(iso)).toBe(Date.parse(iso));
    expect(toMillis(1000)).toBe(1000);
    expect(toMillis(new Date(2000))).toBe(2000);
  });
});

describe("elapsedMsSince", () => {
  it("起点缺失/非法返回 0", () => {
    expect(elapsedMsSince(null, 5000)).toBe(0);
    expect(elapsedMsSince("", 5000)).toBe(0);
  });

  it("now - startedAt，且不为负", () => {
    const start = "2026-01-01T00:00:00.000Z";
    const later = Date.parse("2026-01-01T00:00:05.000Z");
    expect(elapsedMsSince(start, later)).toBe(5000);
    const earlier = Date.parse("2026-01-01T00:00:05.000Z");
    expect(elapsedMsSince("2026-01-01T00:00:10.000Z", earlier)).toBe(0);
  });
});

describe("formatRelativeTime（相对时间分档）", () => {
  // Pin now to local time so day/week boundaries do not drift by timezone.
  const now = dayjs("2026-03-10T12:00:00").valueOf();
  const ago = (n: number, unit: ManipulateType): string => dayjs(now).subtract(n, unit).format();

  it("不足 1 分钟 → 刚刚", () => {
    expect(formatRelativeTime(ago(30, "second"), now)).toBe("刚刚");
  });

  it("1 小时内 → N 分钟前", () => {
    expect(formatRelativeTime(ago(5, "minute"), now)).toBe("5 分钟前");
    expect(formatRelativeTime(ago(59, "minute"), now)).toBe("59 分钟前");
  });

  it("当天且超过 1 小时 → N 小时前", () => {
    expect(formatRelativeTime(ago(3, "hour"), now)).toBe("3 小时前");
  });

  it("前一天 → 昨天（不受相隔小时数影响）", () => {
    expect(formatRelativeTime(ago(1, "day"), now)).toBe("昨天");
    expect(formatRelativeTime(ago(30, "hour"), now)).toBe("昨天");
  });

  it("一周内（非昨天）→ N 天前", () => {
    expect(formatRelativeTime(ago(3, "day"), now)).toBe("3 天前");
  });

  it("超过一周 → 回落绝对日期", () => {
    expect(formatRelativeTime(ago(10, "day"), now)).toBe(dayjs(now).subtract(10, "day").format("YYYY-MM-DD"));
  });

  it("空/非法输入返回空串", () => {
    expect(formatRelativeTime(null)).toBe("");
    expect(formatRelativeTime("not-a-date")).toBe("");
  });
});

describe("durationNextChangeAt（文案变化时刻）", () => {
  const start = Date.UTC(2026, 0, 2, 3, 4, 5);

  it("无法解析的起点不排定时器", () => {
    expect(durationNextChangeAt(null, start)).toBe(Infinity);
    expect(durationNextChangeAt(0, start)).toBe(Infinity);
    expect(durationNextChangeAt("not-a-date", start)).toBe(Infinity);
  });

  it("一小时以内按整秒变化", () => {
    expect(durationNextChangeAt(start, start)).toBe(start + 1_000);
    expect(durationNextChangeAt(start, start + 1_500)).toBe(start + 2_000);
    expect(durationNextChangeAt(start, start + 59_800)).toBe(start + 60_000);
  });

  it("到点恰好跨到一分钟刻度时，落在一小时整点", () => {
    expect(durationNextChangeAt(start, start + 3_599_500)).toBe(start + 3_600_000);
  });

  it("超过一小时后按整分变化", () => {
    expect(durationNextChangeAt(start, start + 3_600_500)).toBe(start + 3_660_000);
    expect(durationNextChangeAt(start, start + 7_200_000)).toBe(start + 7_260_000);
  });

  it("结果总是晚于当前时刻", () => {
    for (const elapsed of [0, 999, 1_000, 59_999, 3_600_000, 86_400_000]) {
      const now = start + elapsed;
      expect(durationNextChangeAt(start, now)).toBeGreaterThan(now);
    }
  });
});

describe("relativeNextChangeAt（相对时间的变化边界）", () => {
  const now = dayjs("2026-01-02T10:00:00").valueOf();
  const minute = 60_000;
  const hour = 3_600_000;
  const midnight = dayjs("2026-01-03T00:00:00").valueOf();

  it("非法输入不排定时器", () => {
    expect(relativeNextChangeAt(null, now)).toBe(Infinity);
    expect(relativeNextChangeAt("not-a-date", now)).toBe(Infinity);
  });

  it("一分钟内 → 跨到第 1 分钟", () => {
    expect(relativeNextChangeAt(now - 30_000, now)).toBe(now - 30_000 + minute);
  });

  it("一小时内 → 下一整分", () => {
    // "10 minutes ago" becomes "11 minutes ago" at the target time's 11th minute tick.
    expect(relativeNextChangeAt(now - 10 * minute, now)).toBe(now + minute);
  });

  it("当天跨小时 → 下一整点，但不越过午夜", () => {
    expect(relativeNextChangeAt(now - 2 * hour, now)).toBe(now + hour);
    const late = dayjs("2026-01-02T23:30:00").valueOf();
    expect(relativeNextChangeAt(late - 2 * hour, late)).toBe(midnight);
  });

  it("昨天 / 几天前 → 只在跨天时变", () => {
    expect(relativeNextChangeAt(dayjs("2026-01-01T20:00:00").valueOf(), now)).toBe(midnight);
    expect(relativeNextChangeAt(dayjs("2025-12-30T08:00:00").valueOf(), now)).toBe(midnight);
  });

  it("超过一周后显示绝对日期，不再变化", () => {
    expect(relativeNextChangeAt(dayjs("2025-12-20T08:00:00").valueOf(), now)).toBe(Infinity);
  });
});

describe("formatExactTime / formatDate", () => {
  it("按固定格式输出", () => {
    const input = "2026-01-02T03:04:05Z";
    expect(formatExactTime(input)).toBe(dayjs(input).format("YYYY-MM-DD HH:mm:ss"));
    expect(formatDate(input)).toBe(dayjs(input).format("YYYY-MM-DD"));
  });

  it("空/非法输入返回空串", () => {
    expect(formatExactTime(null)).toBe("");
    expect(formatDate(undefined)).toBe("");
    expect(formatDate("not-a-date")).toBe("");
  });
});
