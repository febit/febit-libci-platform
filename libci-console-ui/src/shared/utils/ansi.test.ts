/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { describe, expect, it } from "vitest";
import { parseAnsi } from "./ansi";

describe("parseAnsi", () => {
  it("no ANSI returns one plain segment", () => {
    expect(parseAnsi("hello")).toEqual([{ text: "hello" }]);
  });

  it("empty string returns empty array", () => {
    expect(parseAnsi("")).toEqual([]);
  });

  it("standard foreground 31 (red)", () => {
    expect(parseAnsi("\x1B[31mred\x1B[0mplain")).toEqual([{ text: "red", fg: "#cd3131" }, { text: "plain" }]);
  });

  it("bright foreground 91", () => {
    expect(parseAnsi("\x1B[91mbright")).toEqual([{ text: "bright", fg: "#f14c4c" }]);
  });

  it("background 44 (blue)", () => {
    expect(parseAnsi("\x1B[44mbg")).toEqual([{ text: "bg", bg: "#2472c8" }]);
  });

  it("combined SGR: 1;32 bold + green", () => {
    expect(parseAnsi("\x1B[1;32mgreen-bold")).toEqual([{ text: "green-bold", bold: true, fg: "#0dbc79" }]);
  });

  it("bold / italic / underline", () => {
    expect(parseAnsi("\x1B[1mb\x1B[3mi\x1B[4mu")).toEqual([
      { text: "b", bold: true },
      { text: "i", bold: true, italic: true },
      { text: "u", bold: true, italic: true, underline: true },
    ]);
  });

  it("adjacent same-color segments merge", () => {
    expect(parseAnsi("\x1B[31ma\x1B[31mb")).toEqual([{ text: "ab", fg: "#cd3131" }]);
  });

  it("38;5;n extended color: n<16 applies", () => {
    expect(parseAnsi("\x1B[38;5;12mblue")).toEqual([{ text: "blue", fg: "#3b8eea" }]);
  });

  it("38;5;n above 16 colors ignored", () => {
    expect(parseAnsi("\x1B[38;5;200mout")).toEqual([{ text: "out" }]);
  });

  it("unterminated escape kept literally", () => {
    expect(parseAnsi("a\x1B[31")).toEqual([{ text: "a\x1B[31" }]);
  });

  it("strips EL clear-to-end (\\x1b[0K)", () => {
    expect(parseAnsi("progress 00O+\x1B[0K")).toEqual([{ text: "progress 00O+" }]);
  });

  it("strips EL clear-line (\\x1b[2K) and cursor move (\\x1b[1A)", () => {
    expect(parseAnsi("a\x1B[2Kb\x1B[1Ac")).toEqual([{ text: "abc" }]);
  });

  it("strips GitLab Runner progress sequences (section_start prefix)", () => {
    const input = "\x1B[0Ksection_start:1786251643:step_script";
    expect(parseAnsi(input)).toEqual([{ text: "section_start:1786251643:step_script" }]);
  });

  it("sGR + EL: EL strips without clearing style (\\x1b[0K keeps plain red)", () => {
    expect(parseAnsi("\x1B[31mred\x1B[0Kplain\x1B[0m")).toEqual([{ text: "redplain", fg: "#cd3131" }]);
  });

  it("reset 0 clears all styles", () => {
    expect(parseAnsi("\x1B[1;31mstyled\x1B[0mnormal")).toEqual([
      { text: "styled", bold: true, fg: "#cd3131" },
      { text: "normal" },
    ]);
  });

  it("clears whole line on CR + EL", () => {
    expect(parseAnsi("section_start:1:prepare_executor\r\x1B[0K")).toEqual([]);
  });

  it("write after CR overwrites, keeps last", () => {
    expect(parseAnsi("10%\r\x1B[0K50%")).toEqual([{ text: "50%" }]);
  });

  it("bare CR keeps line", () => {
    expect(parseAnsi("abc\r")).toEqual([{ text: "abc" }]);
  });

  it("truncates old segment on CR overwrite, uses new style", () => {
    expect(parseAnsi("\x1B[31mred\x1B[0m\r\x1B[0Kgreen")).toEqual([{ text: "green" }]);
  });

  it("leaves previous line intact on CRLF", () => {
    expect(parseAnsi("abc\r\ndef")).toEqual([{ text: "abc\ndef" }]);
  });

  it("in-place redraw of second line keeps first", () => {
    expect(parseAnsi("abc\nxy\r\x1B[0Kz")).toEqual([{ text: "abc\nz" }]);
  });

  it("redraw drops old content and style", () => {
    expect(parseAnsi("\x1B[31mred\x1B[0m plain\r\x1B[0K\x1B[32mnew")).toEqual([{ text: "new", fg: "#0dbc79" }]);
  });

  it("shorter redraw leaves no old tail", () => {
    expect(parseAnsi("abcdef\r\x1B[0KXY")).toEqual([{ text: "XY" }]);
  });

  it("clears only the tail when EL precedes CR", () => {
    expect(parseAnsi("abc\x1B[0K\rdef")).toEqual([{ text: "def" }]);
  });

  it("repeated CR then write overwrites", () => {
    expect(parseAnsi("abc\r\rxy")).toEqual([{ text: "xy" }]);
  });

  it("keeps content when CR only changes style", () => {
    expect(parseAnsi("abc\r\x1B[31m")).toEqual([{ text: "abc" }]);
  });

  it("equal-length write after CR replaces line", () => {
    expect(parseAnsi("abc\rxyz")).toEqual([{ text: "xyz" }]);
  });

  it("yields no content for EL at line start", () => {
    expect(parseAnsi("\x1B[0K")).toEqual([]);
  });

  it("mixed real-world log", () => {
    const input = "\x1B[32m✓\x1B[0m done in 1.2s\n\x1B[31m✗\x1B[0m failed";
    expect(parseAnsi(input)).toEqual([
      { text: "✓", fg: "#0dbc79" },
      { text: " done in 1.2s\n" },
      { text: "✗", fg: "#cd3131" },
      { text: " failed" },
    ]);
  });
});
