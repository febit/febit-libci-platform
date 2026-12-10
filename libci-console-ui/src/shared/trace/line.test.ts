/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { describe, expect, it } from "vitest";
import { formatTraceTime, parseTraceLine } from "./line";

describe("parseTraceLine", () => {
  it("解析旧版前缀（时间 + 序号 + 通道 + 内容，无操作符）", () => {
    const meta = parseTraceLine("2026-08-09T05:00:43.461903Z 01O Fetching changes...");
    expect(meta).toEqual({
      time: "2026-08-09T05:00:43.461903Z",
      seq: "01",
      channel: "O",
      op: null,
      content: "Fetching changes...",
    });
  });

  it("吞掉与 + 对等的操作符空格（00O \\x1b[0K… → content 无前导空格）", () => {
    const meta = parseTraceLine(
      "2026-08-09T13:46:03.567496Z 00O \x1B[0KRunning with gitlab-runner 19.0.1 (c2831b75)\x1B[0;m",
    );
    expect(meta.time).toBe("2026-08-09T13:46:03.567496Z");
    expect(meta.seq).toBe("00");
    expect(meta.channel).toBe("O");
    expect(meta.op).toBeNull();
    expect(meta.content).toBe("\x1B[0KRunning with gitlab-runner 19.0.1 (c2831b75)\x1B[0;m");
  });

  it("分离追加操作符（00O+ → content 不含 +）", () => {
    const meta = parseTraceLine("2026-08-09T13:46:07.970025Z 00O+section_start:1786283167:step_script");
    expect(meta).toEqual({
      time: "2026-08-09T13:46:07.970025Z",
      seq: "00",
      channel: "O",
      op: "+",
      content: "section_start:1786283167:step_script",
    });
  });

  it("解析 stderr 通道（E）", () => {
    const meta = parseTraceLine("2026-08-09T05:00:45.100000Z 03E error: something");
    expect(meta.channel).toBe("E");
    expect(meta.content).toBe("error: something");
  });

  it("解析 internal 通道（I）", () => {
    const meta = parseTraceLine("2026-08-09T05:00:44.000000Z 04I+$ echo hello");
    expect(meta.channel).toBe("I");
    expect(meta.op).toBe("+");
    expect(meta.content).toBe("$ echo hello");
  });

  it("解析重写操作符（-）", () => {
    const meta = parseTraceLine("2026-08-09T05:00:44.000000Z 00O-progress: 50%");
    expect(meta.op).toBe("-");
    expect(meta.content).toBe("progress: 50%");
  });

  it("剥离行首 ANSI 清除序列后仍能解析时间前缀", () => {
    const meta = parseTraceLine("\x1B[0K2026-08-09T13:46:07.970025Z 00O+section_start:1786283167:step_script");
    expect(meta.time).toBe("2026-08-09T13:46:07.970025Z");
    expect(meta.op).toBe("+");
    expect(meta.content).toBe("section_start:1786283167:step_script");
  });

  it("剥离操作符后的空内容行（00O+\\x1b[0K → content='\\x1b[0K'）", () => {
    const meta = parseTraceLine("2026-08-09T05:00:44.563193Z 00O+\x1B[0K");
    expect(meta.time).toBe("2026-08-09T05:00:44.563193Z");
    expect(meta.seq).toBe("00");
    expect(meta.channel).toBe("O");
    expect(meta.op).toBe("+");
    expect(meta.content).toBe("\x1B[0K");
  });

  it("无前缀的普通行保持原样", () => {
    const meta = parseTraceLine("plain text line");
    expect(meta).toEqual({ time: null, seq: null, channel: null, op: null, content: "plain text line" });
  });

  it("剥离行尾 \\n（后端 text 原样保留行尾符）", () => {
    const meta = parseTraceLine("2026-08-09T13:46:03.567613Z 00O section_start:1786283163:prepare_executor\n");
    expect(meta.time).toBe("2026-08-09T13:46:03.567613Z");
    expect(meta.content).toBe("section_start:1786283163:prepare_executor");
  });

  it("剥离行尾 \\r\\n", () => {
    const meta = parseTraceLine("2026-08-09T13:46:03.567613Z 00O section_start:1786283163:prepare_executor\r\n");
    expect(meta.time).toBe("2026-08-09T13:46:03.567613Z");
    expect(meta.content).toBe("section_start:1786283163:prepare_executor");
  });

  it("剥离行尾裸 \\r（仅未写完的行会带）", () => {
    const meta = parseTraceLine("2026-08-09T13:46:03.567613Z 00O progress: 50%\r");
    expect(meta.time).toBe("2026-08-09T13:46:03.567613Z");
    expect(meta.content).toBe("progress: 50%");
  });

  it("行内裸 CR 与清行序列留在 content（分行只认 \\n）", () => {
    const meta = parseTraceLine("2026-11-01T11:46:28.522029Z 00O section_start:1793533588:prepare_executor\r\x1B[0K\n");
    expect(meta).toEqual({
      time: "2026-11-01T11:46:28.522029Z",
      seq: "00",
      channel: "O",
      op: null,
      content: "section_start:1793533588:prepare_executor\r\x1B[0K",
    });
  });

  it("含行内 CR 的 stderr 行仍解析出通道与操作符", () => {
    const meta = parseTraceLine("2026-11-01T11:46:30.100000Z 03E-error: boom\r\x1B[0K");
    expect(meta.channel).toBe("E");
    expect(meta.op).toBe("-");
    expect(meta.content).toBe("error: boom\r\x1B[0K");
  });

  it("无前缀但含行内 CR 的行保持原样", () => {
    const meta = parseTraceLine("plain\r\x1B[0Ktext");
    expect(meta).toEqual({ time: null, seq: null, channel: null, op: null, content: "plain\r\x1B[0Ktext" });
  });

  it("行尾 \\r\\n 与行内 CR/EL 并存时只剥行尾", () => {
    const meta = parseTraceLine("2026-11-01T11:46:31.000000Z 00O+\x1B[0Kstep\r\x1B[0K\r\n");
    expect(meta.op).toBe("+");
    expect(meta.content).toBe("\x1B[0Kstep\r\x1B[0K");
  });

  it("无前缀普通行同样剥离行尾符", () => {
    const meta = parseTraceLine("plain text line\n");
    expect(meta.content).toBe("plain text line");
  });

  it("支持带时区偏移的时间戳", () => {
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

  it("默认毫秒：HH:mm:ss.SSS（本地时区，不含日期）", () => {
    const s = formatTraceTime(iso, { precision: "ms", zone: "local", showDate: false });
    expect(s).toMatch(/^\d{2}:\d{2}:\d{2}\.\d{3}$/);
  });

  it("秒精度：无小数", () => {
    const s = formatTraceTime(iso, { precision: "s", zone: "local", showDate: false });
    expect(s).toMatch(/^\d{2}:\d{2}:\d{2}$/);
  });

  it("微秒精度：6 位小数", () => {
    const s = formatTraceTime(iso, { precision: "us", zone: "local", showDate: false });
    expect(s.endsWith(".461903")).toBe(true);
  });

  it("uTC 时区与本地时区时分秒不同（时区影响）", () => {
    const local = formatTraceTime(iso, { precision: "s", zone: "local", showDate: false });
    const utc = formatTraceTime(iso, { precision: "s", zone: "utc", showDate: false });
    expect(utc).toBe("05:00:43");
    expect(local).toMatch(/^\d{2}:\d{2}:\d{2}$/);
  });

  it("显示日期前缀", () => {
    const s = formatTraceTime(iso, { precision: "s", zone: "utc", showDate: true });
    expect(s).toBe("2026-08-09 05:00:43");
  });

  it("子秒截断不受时区影响", () => {
    const ms = formatTraceTime(iso, { precision: "ms", zone: "utc", showDate: false });
    expect(ms.endsWith(".461")).toBe(true);
  });

  it("无效时间戳原样返回", () => {
    expect(formatTraceTime("not-a-time", { precision: "ms", zone: "local", showDate: false })).toBe("not-a-time");
  });
});
