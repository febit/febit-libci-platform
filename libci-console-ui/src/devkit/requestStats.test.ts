/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { beforeEach, describe, expect, it } from "vitest";
import {
  avgDurationMs,
  clearRequestStats,
  endpointRanking,
  markRequestEnd,
  markRequestStart,
  requestStats,
} from "./requestStats";

beforeEach(() => {
  clearRequestStats();
});

describe("requestStats", () => {
  it("markRequestStart increments inflight count", () => {
    markRequestStart();
    markRequestStart();
    expect(requestStats.inflight).toBe(2);
  });

  it("successful request counts to success/total/duration and updates endpoint stats", () => {
    markRequestEnd({ method: "GET", url: "/api/x", status: 200, ok: true, canceled: false, du: 10 });
    expect(requestStats.total).toBe(1);
    expect(requestStats.success).toBe(1);
    expect(requestStats.error).toBe(0);
    expect(requestStats.totalMs).toBe(10);
    expect(requestStats.records[0]).toMatchObject({ method: "GET", url: "/api/x", ok: true });
    expect(requestStats.byEndpoint["GET /api/x"]).toEqual({ key: "GET /api/x", count: 1, errors: 0, totalMs: 10 });
  });

  it("failed (non-canceled) request counts to error and endpoint errors", () => {
    markRequestEnd({ method: "POST", url: "/api/y", status: 500, ok: false, canceled: false, du: 20 });
    expect(requestStats.error).toBe(1);
    expect(requestStats.success).toBe(0);
    expect(requestStats.byEndpoint["POST /api/y"]!.errors).toBe(1);
  });

  it("canceled request counts to canceled, not success/error or endpoint errors", () => {
    markRequestEnd({ method: "GET", url: "/api/z", status: 0, ok: false, canceled: true, du: 5 });
    expect(requestStats.canceled).toBe(1);
    expect(requestStats.success).toBe(0);
    expect(requestStats.error).toBe(0);
    expect(requestStats.byEndpoint["GET /api/z"]!.errors).toBe(0);
  });

  it("inflight not negative when end without start", () => {
    markRequestEnd({ method: "GET", url: "/api/w", status: 200, ok: true, canceled: false, du: 1 });
    expect(requestStats.inflight).toBe(0);
  });

  it("avgDurationMs rounds totalMs/total, 0 when empty", () => {
    expect(avgDurationMs.value).toBe(0);
    markRequestEnd({ method: "GET", url: "/a", status: 200, ok: true, canceled: false, du: 3 });
    markRequestEnd({ method: "GET", url: "/b", status: 200, ok: true, canceled: false, du: 5 });
    expect(avgDurationMs.value).toBe(4); // (3+5)/2 = 4
  });

  it("endpointRanking sorted by call count descending", () => {
    markRequestEnd({ method: "GET", url: "/a", status: 200, ok: true, canceled: false, du: 1 });
    for (let i = 0; i < 3; i++) {
      markRequestEnd({ method: "GET", url: "/b", status: 200, ok: true, canceled: false, du: 1 });
    }
    expect(endpointRanking.value.map(e => e.key)).toEqual(["GET /b", "GET /a"]);
  });

  it("records truncated to latest MAX_RECORDS when over limit", () => {
    for (let i = 0; i < 60; i++) {
      markRequestEnd({ method: "GET", url: `/n${i}`, status: 200, ok: true, canceled: false, du: 1 });
    }
    expect(requestStats.records.length).toBeLessThanOrEqual(50);
    expect(requestStats.records[0]!.url).toBe("/n59");
  });

  it("clearRequestStats resets all counters", () => {
    markRequestStart();
    markRequestEnd({ method: "GET", url: "/a", status: 200, ok: true, canceled: false, du: 1 });
    clearRequestStats();
    expect(requestStats).toMatchObject({ total: 0, success: 0, error: 0, canceled: 0, inflight: 0, totalMs: 0 });
    expect(requestStats.records).toEqual([]);
    expect(requestStats.byEndpoint).toEqual({});
  });
});
