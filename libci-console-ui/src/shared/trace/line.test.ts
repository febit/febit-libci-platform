/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { describe, expect, it } from "vitest";
import { formatTraceTime, parseTraceLine } from "./line";

describe("parseTraceLine", () => {
  it("parses legacy prefix (time + seq + channel + content, no op)", () => {
    const meta = parseTraceLine("2026-08-09T05:00:43.461903Z 01O Fetching changes...");
    expect(meta).toEqual({
      time: "2026-08-09T05:00:43.461903Z",
      seq: "01",
      channel: "O",
      op: null,
      content: "Fetching changes...",
    });
  });

  it("swallows op-equivalent space (00O \\x1b[0K... -> no leading content space)", () => {
    const meta = parseTraceLine(
      "2026-08-09T13:46:03.567496Z 00O \x1B[0KRunning with gitlab-runner 19.0.1 (c2831b75)\x1B[0;m",
    );
    expect(meta.time).toBe("2026-08-09T13:46:03.567496Z");
    expect(meta.seq).toBe("00");
    expect(meta.channel).toBe("O");
    expect(meta.op).toBeNull();
    expect(meta.content).toBe("\x1B[0KRunning with gitlab-runner 19.0.1 (c2831b75)\x1B[0;m");
  });

  it("splits append op (00O+ -> content has no +)", () => {
    const meta = parseTraceLine("2026-08-09T13:46:07.970025Z 00O+section_start:1786283167:step_script");
    expect(meta).toEqual({
      time: "2026-08-09T13:46:07.970025Z",
      seq: "00",
      channel: "O",
      op: "+",
      content: "section_start:1786283167:step_script",
    });
  });

  it("parses stderr channel (E)", () => {
    const meta = parseTraceLine("2026-08-09T05:00:45.100000Z 03E error: something");
    expect(meta.channel).toBe("E");
    expect(meta.content).toBe("error: something");
  });

  it("parses internal channel (I)", () => {
    const meta = parseTraceLine("2026-08-09T05:00:44.000000Z 04I+$ echo hello");
    expect(meta.channel).toBe("I");
    expect(meta.op).toBe("+");
    expect(meta.content).toBe("$ echo hello");
  });

  it("parses rewrite op (-)", () => {
    const meta = parseTraceLine("2026-08-09T05:00:44.000000Z 00O-progress: 50%");
    expect(meta.op).toBe("-");
    expect(meta.content).toBe("progress: 50%");
  });

  it("parses time prefix after leading ANSI clear", () => {
    const meta = parseTraceLine("\x1B[0K2026-08-09T13:46:07.970025Z 00O+section_start:1786283167:step_script");
    expect(meta.time).toBe("2026-08-09T13:46:07.970025Z");
    expect(meta.op).toBe("+");
    expect(meta.content).toBe("section_start:1786283167:step_script");
  });

  it("empty content line after op (00O+\\x1b[0K -> content='\\x1b[0K')", () => {
    const meta = parseTraceLine("2026-08-09T05:00:44.563193Z 00O+\x1B[0K");
    expect(meta.time).toBe("2026-08-09T05:00:44.563193Z");
    expect(meta.seq).toBe("00");
    expect(meta.channel).toBe("O");
    expect(meta.op).toBe("+");
    expect(meta.content).toBe("\x1B[0K");
  });

  it("plain line without prefix stays as-is", () => {
    const meta = parseTraceLine("plain text line");
    expect(meta).toEqual({ time: null, seq: null, channel: null, op: null, content: "plain text line" });
  });

  it("strips trailing \\n", () => {
    const meta = parseTraceLine("2026-08-09T13:46:03.567613Z 00O section_start:1786283163:prepare_executor\n");
    expect(meta.time).toBe("2026-08-09T13:46:03.567613Z");
    expect(meta.content).toBe("section_start:1786283163:prepare_executor");
  });

  it("strips trailing \\r\\n", () => {
    const meta = parseTraceLine("2026-08-09T13:46:03.567613Z 00O section_start:1786283163:prepare_executor\r\n");
    expect(meta.time).toBe("2026-08-09T13:46:03.567613Z");
    expect(meta.content).toBe("section_start:1786283163:prepare_executor");
  });

  it("strips trailing bare \\r", () => {
    const meta = parseTraceLine("2026-08-09T13:46:03.567613Z 00O progress: 50%\r");
    expect(meta.time).toBe("2026-08-09T13:46:03.567613Z");
    expect(meta.content).toBe("progress: 50%");
  });

  it("keeps inline CR and clear sequence in content", () => {
    const meta = parseTraceLine("2026-11-01T11:46:28.522029Z 00O section_start:1793533588:prepare_executor\r\x1B[0K\n");
    expect(meta).toEqual({
      time: "2026-11-01T11:46:28.522029Z",
      seq: "00",
      channel: "O",
      op: null,
      content: "section_start:1793533588:prepare_executor\r\x1B[0K",
    });
  });

  it("stderr line with inline CR still parses channel and op", () => {
    const meta = parseTraceLine("2026-11-01T11:46:30.100000Z 03E-error: boom\r\x1B[0K");
    expect(meta.channel).toBe("E");
    expect(meta.op).toBe("-");
    expect(meta.content).toBe("error: boom\r\x1B[0K");
  });

  it("prefix-less line with inline CR stays as-is", () => {
    const meta = parseTraceLine("plain\r\x1B[0Ktext");
    expect(meta).toEqual({ time: null, seq: null, channel: null, op: null, content: "plain\r\x1B[0Ktext" });
  });

  it("strips only trailing \\r\\n when inline CR/EL present", () => {
    const meta = parseTraceLine("2026-11-01T11:46:31.000000Z 00O+\x1B[0Kstep\r\x1B[0K\r\n");
    expect(meta.op).toBe("+");
    expect(meta.content).toBe("\x1B[0Kstep\r\x1B[0K");
  });

  it("plain line also strips trailing newline", () => {
    const meta = parseTraceLine("plain text line\n");
    expect(meta.content).toBe("plain text line");
  });

  it("supports timestamps with timezone offset", () => {
    const meta = parseTraceLine("2026-08-09T13:00:43.461903+08:00 02O build ok");
    expect(meta.time).toBe("2026-08-09T13:00:43.461903+08:00");
    expect(meta.seq).toBe("02");
    expect(meta.channel).toBe("O");
    expect(meta.op).toBeNull();
    expect(meta.content).toBe("build ok");
  });
});

describe("formatTraceTime", () => {
  const iso = "2026-08-09T05:00:43.461903Z";

  it("default ms: HH:mm:ss.SSS (local, no date)", () => {
    const s = formatTraceTime(iso, { precision: "ms", zone: "local", showDate: false });
    expect(s).toMatch(/^\d{2}:\d{2}:\d{2}\.\d{3}$/);
  });

  it("second precision: no decimals", () => {
    const s = formatTraceTime(iso, { precision: "s", zone: "local", showDate: false });
    expect(s).toMatch(/^\d{2}:\d{2}:\d{2}$/);
  });

  it("microsecond precision: 6 decimals", () => {
    const s = formatTraceTime(iso, { precision: "us", zone: "local", showDate: false });
    expect(s.endsWith(".461903")).toBe(true);
  });

  it("local and UTC times differ by timezone", () => {
    const local = formatTraceTime(iso, { precision: "s", zone: "local", showDate: false });
    const utc = formatTraceTime(iso, { precision: "s", zone: "utc", showDate: false });
    expect(utc).toBe("05:00:43");
    expect(local).toMatch(/^\d{2}:\d{2}:\d{2}$/);
  });

  it("shows date prefix", () => {
    const s = formatTraceTime(iso, { precision: "s", zone: "utc", showDate: true });
    expect(s).toBe("2026-08-09 05:00:43");
  });

  it("subsecond truncation ignores timezone", () => {
    const ms = formatTraceTime(iso, { precision: "ms", zone: "utc", showDate: false });
    expect(ms.endsWith(".461")).toBe(true);
  });

  it("invalid timestamp returned as-is", () => {
    expect(formatTraceTime("not-a-time", { precision: "ms", zone: "local", showDate: false })).toBe("not-a-time");
  });
});
