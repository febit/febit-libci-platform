/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { TraceLine } from "./types";

/** `anchor` is the 1-based line number of the first row. */
export interface Slice {
  lines: TraceLine[];
  anchor: number;
  total: number;
  finished: boolean;
  before: number | null;
  /** Server verdict on the trailing line: a partial line must be re-delivered, never stepped over. */
  lastLineComplete?: boolean;
}

export type ApplyMode = "replace" | "append" | "prepend";

export type ChangeKind = "append" | "prepend" | "trim" | "replace" | "clear" | "none";

export interface WindowState {
  lines: TraceLine[];
  anchor: number;
}

export const DEFAULT_MAX_LINES = 5000;
export const DEFAULT_HEAD_RATIO = 3;
export const DEFAULT_TAIL_RATIO = 7;

export type TrimDirection = "head" | "tail" | "both";

export interface TrimOptions {
  maxLines: number;
  headRatio: number;
  tailRatio: number;
  direction: TrimDirection;
}

export const DEFAULT_TRIM_OPTIONS: TrimOptions = {
  maxLines: DEFAULT_MAX_LINES,
  headRatio: DEFAULT_HEAD_RATIO,
  tailRatio: DEFAULT_TAIL_RATIO,
  direction: "both",
};

export interface TrimPlan {
  headDrop: number;
  tailDrop: number;
  anchor: number;
}

export function planTrim(window: WindowState, opts: TrimOptions): TrimPlan {
  const overflow = window.lines.length - opts.maxLines;
  if (overflow <= 0) {
    return {
      headDrop: 0,
      tailDrop: 0,
      anchor: window.anchor,
    };
  }
  let headDrop: number;
  let tailDrop: number;
  if (opts.direction === "head") {
    headDrop = overflow;
    tailDrop = 0;
  } else if (opts.direction === "tail") {
    headDrop = 0;
    tailDrop = overflow;
  } else {
    const total = opts.headRatio + opts.tailRatio;
    if (total <= 0) {
      headDrop = overflow;
      tailDrop = 0;
    } else {
      headDrop = Math.floor((overflow * opts.headRatio) / total);
      tailDrop = overflow - headDrop;
    }
  }
  return {
    headDrop,
    tailDrop,
    anchor: window.anchor + headDrop,
  };
}

export type AppendPlan =
  | { kind: "none" }
  | { kind: "reload" }
  | { kind: "append"; added: TraceLine[] }
  | { kind: "replace"; dstStart: number; overlap: TraceLine[]; added: TraceLine[] };

export function planAppend(window: WindowState, slice: Slice): AppendPlan {
  if (slice.lines.length === 0) {
    return { kind: "none" };
  }
  const curEnd = window.anchor + window.lines.length - 1;
  const pageStart = slice.anchor;
  const pageEnd = pageStart + slice.lines.length - 1;

  if (pageStart < window.anchor) {
    return { kind: "reload" };
  }
  if (pageStart > curEnd) {
    if (pageStart > curEnd + 1) {
      return { kind: "reload" };
    }
    return { kind: "append", added: slice.lines };
  }
  const overlapCount = Math.min(pageEnd, curEnd) - pageStart + 1;
  return {
    kind: "replace",
    dstStart: pageStart - window.anchor,
    overlap: slice.lines.slice(0, overlapCount),
    added: slice.lines.slice(overlapCount),
  };
}

export interface PrependPlan {
  lines: TraceLine[];
  anchor: number;
}

export function planPrepend(window: WindowState, slice: Slice): PrependPlan | undefined {
  if (slice.lines.length === 0) {
    return undefined;
  }
  const pageEnd = slice.anchor + slice.lines.length - 1;
  if (pageEnd < window.anchor) {
    return { lines: slice.lines, anchor: slice.anchor };
  }
  const keepCount = window.anchor - slice.anchor;
  if (keepCount <= 0) {
    return undefined;
  }
  return { lines: slice.lines.slice(0, keepCount), anchor: slice.anchor };
}

export interface Meta {
  total: number;
  finished: boolean;
  before: number | null;
}

export function reduceMeta(currentBefore: number | null, slice: Slice, mode: ApplyMode): Meta {
  return {
    total: slice.total,
    finished: slice.finished,
    before: mode === "append" ? currentBefore : slice.before,
  };
}

export interface ApplyResult {
  reload: boolean;
  tailDrop: number;
}

export class TraceBufferCore {
  private readonly _trimOptions: TrimOptions;

  constructor(trim?: Partial<TrimOptions>) {
    this._trimOptions = { ...DEFAULT_TRIM_OPTIONS, ...trim };
  }

  private _lines: TraceLine[] = [];

  get lines(): TraceLine[] {
    return this._lines;
  }

  private _anchor = 1;

  get anchor(): number {
    return this._anchor;
  }

  private _before: number | null = null;

  get before(): number | null {
    return this._before;
  }

  private _total = 0;

  get total(): number {
    return this._total;
  }

  private _finished = false;

  get finished(): boolean {
    return this._finished;
  }

  private _rev = 0;

  get rev(): number {
    return this._rev;
  }

  private _change: ChangeKind = "clear";

  get change(): ChangeKind {
    return this._change;
  }

  apply(slice: Slice, mode: ApplyMode, followTail: boolean): ApplyResult {
    if (mode === "append") {
      return this._applyAppend(slice, followTail);
    }
    this._applyMeta(slice, mode);
    let tailDrop = 0;
    if (mode === "replace") {
      this._applyReplace(slice);
      this._change = "replace";
    } else {
      const trim = this._applyPrepend(slice);
      this._change = trim == null ? "none" : "prepend";
      tailDrop = trim?.tailDrop ?? 0;
    }
    this._rev++;
    return { reload: false, tailDrop };
  }

  markFinished(): void {
    if (!this._finished) {
      this._finished = true;
      this._change = "none";
      this._rev++;
    }
  }

  reset(): void {
    this._lines = [];
    this._anchor = 1;
    this._before = null;
    this._total = 0;
    this._finished = false;
    this._change = "clear";
    this._rev++;
  }

  private _applyAppend(slice: Slice, followTail: boolean): ApplyResult {
    const plan = planAppend(this._window(), slice);
    if (plan.kind === "reload") {
      return { reload: true, tailDrop: 0 };
    }
    this._applyMeta(slice, "append");
    let tailDrop = 0;
    if (plan.kind === "append") {
      this._lines.push(...plan.added);
      const trim = this._applyTrim(followTail ? "head" : "both");
      tailDrop = trim.tailDrop;
      this._change = trim.headDrop > 0 || trim.tailDrop > 0 ? "trim" : "append";
    } else if (plan.kind === "replace") {
      const merged = this._lines.slice();
      merged.splice(plan.dstStart, plan.overlap.length, ...plan.overlap);
      merged.push(...plan.added);
      this._lines = merged;
      tailDrop = this._applyTrim(followTail ? "head" : "both").tailDrop;
      this._change = "replace";
    } else {
      this._change = "none";
    }
    this._rev++;
    return { reload: false, tailDrop };
  }

  private _applyReplace(slice: Slice): void {
    this._lines = slice.lines;
    this._anchor = slice.anchor;
  }

  private _applyPrepend(slice: Slice): TrimPlan | null {
    const plan = planPrepend(this._window(), slice);
    if (!plan) {
      return null;
    }
    this._lines = [...plan.lines, ...this._lines];
    this._anchor = plan.anchor;
    return this._applyTrim("tail");
  }

  private _applyMeta(slice: Slice, mode: ApplyMode): void {
    const meta = reduceMeta(this._before, slice, mode);
    this._total = meta.total;
    this._finished = meta.finished;
    this._before = meta.before;
  }

  private _window(): WindowState {
    return { lines: this._lines, anchor: this._anchor };
  }

  private _applyTrim(direction: TrimDirection): TrimPlan {
    const plan = planTrim(this._window(), { ...this._trimOptions, direction });
    if (plan.headDrop > 0 || plan.tailDrop > 0) {
      this._lines = this._lines.slice(plan.headDrop, this._lines.length - plan.tailDrop);
    }
    this._anchor = plan.anchor;
    return plan;
  }
}
