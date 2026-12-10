/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { describe, expect, it } from "vitest";
import { parseAnsi } from "./ansi";

describe("parseAnsi", () => {
  it("无 ANSI 序列时返回单段原样文本", () => {
    expect(parseAnsi("hello")).toEqual([{ text: "hello" }]);
  });

  it("空串返回空数组", () => {
    expect(parseAnsi("")).toEqual([]);
  });

  it("标准前景色 31（红）", () => {
    expect(parseAnsi("\x1B[31mred\x1B[0mplain")).toEqual([{ text: "red", fg: "#cd3131" }, { text: "plain" }]);
  });

  it("亮色前景 91", () => {
    expect(parseAnsi("\x1B[91mbright")).toEqual([{ text: "bright", fg: "#f14c4c" }]);
  });

  it("背景色 44（蓝）", () => {
    expect(parseAnsi("\x1B[44mbg")).toEqual([{ text: "bg", bg: "#2472c8" }]);
  });

  it("复合 SGR：1;32 粗体 + 绿", () => {
    expect(parseAnsi("\x1B[1;32mgreen-bold")).toEqual([{ text: "green-bold", bold: true, fg: "#0dbc79" }]);
  });

  it("粗体 / 斜体 / 下划线", () => {
    expect(parseAnsi("\x1B[1mb\x1B[3mi\x1B[4mu")).toEqual([
      { text: "b", bold: true },
      { text: "i", bold: true, italic: true },
      { text: "u", bold: true, italic: true, underline: true },
    ]);
  });

  it("同色相邻段合并（状态未变不切段）", () => {
    expect(parseAnsi("\x1B[31ma\x1B[31mb")).toEqual([{ text: "ab", fg: "#cd3131" }]);
  });

  it("38;5;n 扩展色：n<16 生效", () => {
    expect(parseAnsi("\x1B[38;5;12mblue")).toEqual([{ text: "blue", fg: "#3b8eea" }]);
  });

  it("38;5;n 超出 16 色忽略（保持默认）", () => {
    expect(parseAnsi("\x1B[38;5;200mout")).toEqual([{ text: "out" }]);
  });

  it("未闭合的转义序列（无 m 结尾）按字面保留", () => {
    expect(parseAnsi("a\x1B[31")).toEqual([{ text: "a\x1B[31" }]);
  });

  it("剥离 EL 清除行尾序列（\\x1b[0K）", () => {
    expect(parseAnsi("progress 00O+\x1B[0K")).toEqual([{ text: "progress 00O+" }]);
  });

  it("剥离 EL 清除整行（\\x1b[2K）与光标移动（\\x1b[1A）", () => {
    expect(parseAnsi("a\x1B[2Kb\x1B[1Ac")).toEqual([{ text: "abc" }]);
  });

  it("剥离 GitLab Runner 进度条混合序列（section_start 前缀）", () => {
    const input = "\x1B[0Ksection_start:1786251643:step_script";
    expect(parseAnsi(input)).toEqual([{ text: "section_start:1786251643:step_script" }]);
  });

  it("sGR 与 EL 混合：EL 只剥离不清样式，样式延续到同段（\\x1b[0K 后 plain 仍为红色）", () => {
    expect(parseAnsi("\x1B[31mred\x1B[0Kplain\x1B[0m")).toEqual([{ text: "redplain", fg: "#cd3131" }]);
  });

  it("重置 0 清除全部样式", () => {
    expect(parseAnsi("\x1B[1;31mstyled\x1B[0mnormal")).toEqual([
      { text: "styled", bold: true, fg: "#cd3131" },
      { text: "normal" },
    ]);
  });

  it("行内 CR 回行首后 EL 清行：整行内容被抹掉", () => {
    expect(parseAnsi("section_start:1:prepare_executor\r\x1B[0K")).toEqual([]);
  });

  it("行内 CR 后写入覆盖，只留后者", () => {
    expect(parseAnsi("10%\r\x1B[0K50%")).toEqual([{ text: "50%" }]);
  });

  it("裸 CR 不清行（只回行首，文本仍在）", () => {
    expect(parseAnsi("abc\r")).toEqual([{ text: "abc" }]);
  });

  it("行内 CR 覆盖按写入位置截断已有段，样式取新段", () => {
    expect(parseAnsi("\x1B[31mred\x1B[0m\r\x1B[0Kgreen")).toEqual([{ text: "green" }]);
  });

  it("合并换行 CRLF 不覆盖上一行内容", () => {
    expect(parseAnsi("abc\r\ndef")).toEqual([{ text: "abc\ndef" }]);
  });

  it("多行文本中第二行原地重绘不影响第一行", () => {
    expect(parseAnsi("abc\nxy\r\x1B[0Kz")).toEqual([{ text: "abc\nz" }]);
  });

  it("重绘时丢弃已提交段的旧内容与旧样式", () => {
    expect(parseAnsi("\x1B[31mred\x1B[0m plain\r\x1B[0K\x1B[32mnew")).toEqual([{ text: "new", fg: "#0dbc79" }]);
  });

  it("重绘写入更短时旧尾巴不残留", () => {
    expect(parseAnsi("abcdef\r\x1B[0KXY")).toEqual([{ text: "XY" }]);
  });

  it("行内 EL 在 CR 之前只清行尾，不改变随后的覆盖结果", () => {
    expect(parseAnsi("abc\x1B[0K\rdef")).toEqual([{ text: "def" }]);
  });

  it("连续 CR 只回行首，随后写入照常覆盖", () => {
    expect(parseAnsi("abc\r\rxy")).toEqual([{ text: "xy" }]);
  });

  it("回行首后仅切换样式不写入时不清内容", () => {
    expect(parseAnsi("abc\r\x1B[31m")).toEqual([{ text: "abc" }]);
  });

  it("回行首后等长写入替换整行", () => {
    expect(parseAnsi("abc\rxyz")).toEqual([{ text: "xyz" }]);
  });

  it("行首单独 EL 不产生内容", () => {
    expect(parseAnsi("\x1B[0K")).toEqual([]);
  });

  it("真实日志混合场景", () => {
    const input = "\x1B[32m✓\x1B[0m done in 1.2s\n\x1B[31m✗\x1B[0m failed";
    expect(parseAnsi(input)).toEqual([
      { text: "✓", fg: "#0dbc79" },
      { text: " done in 1.2s\n" },
      { text: "✗", fg: "#cd3131" },
      { text: " failed" },
    ]);
  });
});
