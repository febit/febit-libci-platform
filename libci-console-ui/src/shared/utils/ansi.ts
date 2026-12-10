/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
export interface AnsiSegment {
  text: string;
  fg?: string;
  bg?: string;
  bold?: boolean;
  italic?: boolean;
  underline?: boolean;
}

const PALETTE: readonly string[] = [
  "#000000",
  "#cd3131",
  "#0dbc79",
  "#e5e510",
  "#2472c8",
  "#bc3fbc",
  "#11a8cd",
  "#e5e5e5",
  "#666666",
  "#f14c4c",
  "#23d18b",
  "#f5f543",
  "#3b8eea",
  "#d670d6",
  "#29b8db",
  "#ffffff",
];

interface AnsiState {
  fg?: string;
  bg?: string;
  bold: boolean;
  italic: boolean;
  underline: boolean;
}

const DEFAULT_STATE: AnsiState = { fg: undefined, bg: undefined, bold: false, italic: false, underline: false };

function colorOf(code: number): string | undefined {
  return PALETTE[code];
}

/** SGR contract: mode 5 (256-color) carries 1 extra param, mode 2 (RGB) carries 3, others none. */
function sgrParamSpan(mode: number | undefined): number {
  if (mode === 5) {
    return 2;
  }
  if (mode === 2) {
    return 4;
  }
  return 1;
}

function applySgr(state: AnsiState, params: number[]): void {
  for (let i = 0; i < params.length; i++) {
    const p = params[i];
    if (p === undefined) {
      continue;
    }
    if (p === 0) {
      Object.assign(state, DEFAULT_STATE);
    } else if (p === 1) {
      state.bold = true;
    } else if (p === 3) {
      state.italic = true;
    } else if (p === 4) {
      state.underline = true;
    } else if (p === 22) {
      state.bold = false;
    } else if (p === 23) {
      state.italic = false;
    } else if (p === 24) {
      state.underline = false;
    } else if (p >= 30 && p <= 37) {
      state.fg = colorOf(p - 30);
    } else if (p >= 90 && p <= 97) {
      state.fg = colorOf(p - 90 + 8);
    } else if (p >= 40 && p <= 47) {
      state.bg = colorOf(p - 40);
    } else if (p >= 100 && p <= 107) {
      state.bg = colorOf(p - 100 + 8);
    } else if (p === 38 || p === 48) {
      const mode = params[i + 1];
      if (mode === 5) {
        const paletteIndex = params[i + 2];
        if (paletteIndex != null && paletteIndex < 16) {
          if (p === 38) {
            state.fg = colorOf(paletteIndex);
          } else {
            state.bg = colorOf(paletteIndex);
          }
        }
      }
      i += sgrParamSpan(mode);
    }
  }
}

function stateEquals(a: AnsiState, b: AnsiState): boolean {
  return a.fg === b.fg && a.bg === b.bg && a.bold === b.bold && a.italic === b.italic && a.underline === b.underline;
}

interface CsiMatch {
  end: number;
  endChar: string;
  params: number[];
}

function tryParseCsi(input: string, start: number): CsiMatch | null {
  const inputLength = input.length;
  let cursor = start + 2;
  while (cursor < inputLength) {
    const code = input.charCodeAt(cursor);
    if (code >= 0x40 && code <= 0x7e) {
      break;
    }
    if (code >= 0x30 && code <= 0x3f) {
      cursor++;
      continue;
    }
    return null;
  }
  if (cursor >= inputLength) {
    return null;
  }
  const endCode = input.charCodeAt(cursor);
  if (endCode < 0x40 || endCode > 0x7e) {
    return null;
  }
  const endChar = String.fromCharCode(endCode);
  const paramText = input.slice(start + 2, cursor);
  const params = paramText
    .split(";")
    .filter(part => part !== "")
    .map(part => Number(part));
  return { end: cursor + 1, endChar, params };
}

/**
 * SGR coloring plus in-line control: CR rewinds to the current line start, EL erases from the write head
 * (CI redraws a line in place), CRLF ends the line instead of overwriting it.
 */
export function parseAnsi(input: string): AnsiSegment[] {
  if (!input.includes("\x1B[") && !input.includes("\r")) {
    return input === "" ? [] : [{ text: input }];
  }
  const segments: AnsiSegment[] = [];
  let state: AnsiState = { ...DEFAULT_STATE };
  let buffer = "";
  let flushed = 0;
  let col = 0;
  let lineStart = 0;
  const inputLength = input.length;
  const renderedLength = (): number => flushed + buffer.length;
  const flush = (): void => {
    if (buffer === "") {
      return;
    }
    const seg: AnsiSegment = { text: buffer };
    if (state.fg) {
      seg.fg = state.fg;
    }
    if (state.bg) {
      seg.bg = state.bg;
    }
    if (state.bold) {
      seg.bold = true;
    }
    if (state.italic) {
      seg.italic = true;
    }
    if (state.underline) {
      seg.underline = true;
    }
    segments.push(seg);
    flushed += buffer.length;
    buffer = "";
  };
  const truncate = (length: number): void => {
    if (length >= renderedLength()) {
      return;
    }
    if (length >= flushed) {
      buffer = buffer.slice(0, length - flushed);
      return;
    }
    buffer = "";
    let excess = flushed - length;
    while (excess > 0) {
      const last = segments[segments.length - 1];
      if (!last) {
        break;
      }
      if (last.text.length <= excess) {
        excess -= last.text.length;
        segments.pop();
      } else {
        last.text = last.text.slice(0, last.text.length - excess);
        excess = 0;
      }
    }
    flushed = length;
  };
  // Writing over earlier text drops the overwritten tail; CI progress output always clears the line first.
  const put = (ch: string): void => {
    if (col < renderedLength()) {
      truncate(col);
    }
    buffer += ch;
    col++;
    if (ch === "\n") {
      lineStart = renderedLength();
    }
  };
  let pos = 0;
  while (pos < inputLength) {
    const ch = input.charAt(pos);
    if (ch === "\x1B" && input[pos + 1] === "[") {
      const csi = tryParseCsi(input, pos);
      if (csi) {
        if (csi.endChar === "m") {
          if (csi.params.length > 0) {
            const next: AnsiState = { ...state };
            applySgr(next, csi.params);
            if (!stateEquals(next, state)) {
              flush();
              state = next;
            }
          }
        } else if (csi.endChar === "K" && (csi.params[0] ?? 0) === 0) {
          truncate(col);
        }
        pos = csi.end;
        continue;
      }
    }
    if (ch === "\r") {
      col = input.charAt(pos + 1) === "\n" ? renderedLength() : lineStart;
      pos++;
      continue;
    }
    put(ch);
    pos++;
  }
  flush();
  return segments;
}
