/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */

// Protocol: `<ISO timestamp> <seq><channel><op><content>`; the `00O+` marker is not user content.

export interface TraceLineMeta {
  time: string | null;
  seq: string | null;
  channel: "O" | "E" | "I" | null;
  op: "+" | "-" | null;
  content: string;
}

const CSI_ANY_RE = "(?:\\x1B\\[[\\x30-\\x3F]*[\\x20-\\x2F]*[\\x40-\\x7E])*";

const TRACE_PREFIX_RE = new RegExp(
  // `[\s\S]` and not `.`: a CR inside a line is in-line control, so it must not stop the match.
  `^${CSI_ANY_RE}(\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}(?:\\.\\d+)?(?:Z|[+-]\\d{2}:\\d{2}))\\s+(\\d+)([IOE])([-+ ])?([\\s\\S]*)$`,
);

function stripEol(line: string): string {
  if (line.endsWith("\r\n")) {
    return line.slice(0, -2);
  }
  if (line.endsWith("\n") || line.endsWith("\r")) {
    return line.slice(0, -1);
  }
  return line;
}

export function parseTraceLine(line: string): TraceLineMeta {
  const text = stripEol(line);
  const match = TRACE_PREFIX_RE.exec(text);
  if (!match) {
    return { time: null, seq: null, channel: null, op: null, content: text };
  }
  return {
    time: match[1] ?? null,
    seq: match[2] ?? null,
    channel: channelOf(match[3]),
    op: opOf(match[4]),
    content: match[5] ?? "",
  };
}

function channelOf(char: string | undefined): TraceLineMeta["channel"] {
  if (char === "E" || char === "I") {
    return char;
  }
  return "O";
}

function opOf(char: string | undefined): TraceLineMeta["op"] {
  if (char === "+" || char === "-") {
    return char;
  }
  return null;
}

export type TraceTimePrecision = "s" | "ms" | "us";
export type TraceTimeZone = "local" | "utc";

export interface TraceTimeOptions {
  precision: TraceTimePrecision;
  zone: TraceTimeZone;
  showDate: boolean;
}

export function formatTraceTime(iso: string, opts: TraceTimeOptions): string {
  const date = new Date(iso);
  if (Number.isNaN(date.getTime())) {
    return iso;
  }
  const pad = (value: number, length = 2): string => String(value).padStart(length, "0");

  const utc = opts.zone === "utc";
  const year = utc ? date.getUTCFullYear() : date.getFullYear();
  const month = utc ? date.getUTCMonth() + 1 : date.getMonth() + 1;
  const day = utc ? date.getUTCDate() : date.getDate();
  const hour = utc ? date.getUTCHours() : date.getHours();
  const minute = utc ? date.getUTCMinutes() : date.getMinutes();
  const second = utc ? date.getUTCSeconds() : date.getSeconds();

  let out = `${pad(hour)}:${pad(minute)}:${pad(second)}`;
  const fraction = /\.(\d+)/.exec(iso)?.[1] ?? "";
  const fractionMicros = fraction.padEnd(6, "0").slice(0, 6);
  if (opts.precision === "ms") {
    out += `.${fractionMicros.slice(0, 3)}`;
  } else if (opts.precision === "us") {
    out += `.${fractionMicros}`;
  }

  if (opts.showDate) {
    out = `${pad(year, 4)}-${pad(month)}-${pad(day)} ${out}`;
  }
  return out;
}
