/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { describe, expect, it } from "vitest";
import { parseAnsi } from "../utils/ansi";
import fixtureLog from "./__fixtures__/runner-trace-1-1.log?raw";
import { formatTraceTime, parseTraceLine } from "./line";

/** Mirrors the backend reader: LF alone ends a line, CR stays inside it. */
function splitSegments(text: string): string[] {
  const segs: string[] = [];
  let start = 0;
  for (let i = 0; i < text.length; i++) {
    if (text[i] === "\n") {
      segs.push(text.slice(start, i + 1));
      start = i + 1;
    }
  }
  if (start < text.length) {
    segs.push(text.slice(start));
  }
  return segs;
}

function plain(segments: ReturnType<typeof parseAnsi>): string {
  return segments.map(s => s.text).join("");
}

describe("真实 Runner 日志解析（fixture: runner-trace-1-1.log）", () => {
  const segments = splitSegments(fixtureLog);

  it("fixture 按段拆分后每段都应能解析出时间戳", () => {
    expect(segments.length).toBeGreaterThan(0);
    for (const [i, seg] of segments.entries()) {
      const meta = parseTraceLine(seg);
      expect(meta.time, `第 ${i} 段无法解析时间戳: ${JSON.stringify(seg)}`).toBeTruthy();
    }
  });

  it("每段都应正确分离序号/通道/操作符，且 content 不再含协议标记", () => {
    for (const [i, seg] of segments.entries()) {
      const meta = parseTraceLine(seg);
      expect(meta.seq, `第 ${i} 段: ${JSON.stringify(seg)}`).toBeTruthy();
      expect(meta.channel, `第 ${i} 段: ${JSON.stringify(seg)}`).toMatch(/^[IOE]$/);
      expect(meta.content, `第 ${i} 段残留协议标记: ${JSON.stringify(seg)}`).not.toMatch(/^\d+[IOE]/);
    }
  });

  it("剥离 ANSI 后无转义序列残留（控制序列全部被剥离或渲染）", () => {
    for (const [i, seg] of segments.entries()) {
      const meta = parseTraceLine(seg);
      const text = plain(parseAnsi(meta.content));
      expect(text.includes("\x1B"), `第 ${i} 段残留 ESC: ${JSON.stringify(seg)}`).toBe(false);
    }
  });

  it("section_start 行精确解析（无 op，操作符位置的空格被吞掉）", () => {
    const line = "2026-08-09T13:46:03.567613Z 00O section_start:1786283163:prepare_executor\n";
    const meta = parseTraceLine(line);
    expect(meta).toEqual({
      time: "2026-08-09T13:46:03.567613Z",
      seq: "00",
      channel: "O",
      op: null,
      content: "section_start:1786283163:prepare_executor",
    });
  });

  it("00O+ 追加行精确解析（带 op，无 channel 后空格）", () => {
    const line =
      '2026-08-09T13:46:03.567614Z 00O+\x1B[0K\x1B[0K\x1B[36;1mPreparing the "docker" executor\x1B[0;m\x1B[0;m\n';
    const meta = parseTraceLine(line);
    expect(meta).toEqual({
      time: "2026-08-09T13:46:03.567614Z",
      seq: "00",
      channel: "O",
      op: "+",
      content: '\x1B[0K\x1B[0K\x1B[36;1mPreparing the "docker" executor\x1B[0;m\x1B[0;m',
    });
    const segs = parseAnsi(meta.content);
    expect(segs[0]).toEqual({ text: 'Preparing the "docker" executor', fg: "#11a8cd", bold: true });
  });

  it("01O 多位数序号行精确解析", () => {
    const line = "2026-08-09T13:46:07.086313Z 01O Running on runner-eyjrawqio-project-0-concurrent-0 via mf79...\n";
    const meta = parseTraceLine(line);
    expect(meta).toEqual({
      time: "2026-08-09T13:46:07.086313Z",
      seq: "01",
      channel: "O",
      op: null,
      content: "Running on runner-eyjrawqio-project-0-concurrent-0 via mf79...",
    });
  });

  it("绿色加粗内容（\\x1b[32;1m）渲染为绿色粗体（操作符空格已吞，content 无前导空格）", () => {
    const line =
      "2026-08-09T13:46:07.459559Z 01O \x1B[32;1mGitaly correlation ID: 3e621ed82de443948c571b361bb05994\x1B[0;m\n";
    const meta = parseTraceLine(line);
    const segs = parseAnsi(meta.content);
    expect(segs[0]).toEqual({
      text: "Gitaly correlation ID: 3e621ed82de443948c571b361bb05994",
      fg: "#0dbc79",
      bold: true,
    });
  });

  it("每行解析出的时间都可通过 formatTraceTime 格式化", () => {
    const opts = { precision: "ms" as const, zone: "utc" as const, showDate: false };
    const times = segments.map(seg => parseTraceLine(seg).time).filter((t): t is string => t !== null);
    expect(times.length).toBe(segments.length);
    for (const t of times) {
      expect(formatTraceTime(t, opts)).toMatch(/^\d{2}:\d{2}:\d{2}\.\d{3}$/);
    }
  });

  it("行内 CR + EL 的 section 标记不额外成行且渲染为空", () => {
    const line = "2026-11-01T11:46:28.522029Z 00O section_start:1793533588:prepare_executor\r\x1B[0K\n";

    const segs = splitSegments(line);

    expect(segs).toHaveLength(1);
    const meta = parseTraceLine(segs[0]!);
    expect(meta.time).toBe("2026-11-01T11:46:28.522029Z");
    expect(parseAnsi(meta.content)).toEqual([]);
  });
});
