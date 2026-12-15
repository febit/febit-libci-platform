/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { Slice } from "./buffer";
import { DEFAULT_TRIM_OPTIONS, planAppend, planPrepend, planTrim, reduceMeta, TraceBufferCore } from "./buffer";
import type { TraceLine } from "./types";
import { describe, expect, it } from "vitest";

const line = (text: string): TraceLine => ({ text });

function slice(anchor: number, texts: string[], extra?: Partial<Slice>): Slice {
  return {
    lines: texts.map(line),
    anchor,
    total: 0,
    finished: false,
    before: null,
    ...extra,
  };
}

describe("planTrim", () => {
  const window = (len: number, anchor = 10) => ({
    lines: Array.from({ length: len }, (_, i) => line(`l${i}`)),
    anchor,
  });

  it("under limit -> no trim", () => {
    expect(planTrim(window(2), { ...DEFAULT_TRIM_OPTIONS, maxLines: 5 })).toEqual({
      headDrop: 0,
      tailDrop: 0,
      anchor: 10,
    });
  });

  it("exactly at limit -> no trim", () => {
    expect(planTrim(window(3), { ...DEFAULT_TRIM_OPTIONS, maxLines: 3 })).toEqual({
      headDrop: 0,
      tailDrop: 0,
      anchor: 10,
    });
  });

  it("head over limit -> drops head, anchor moves by overflow", () => {
    expect(planTrim(window(7), { ...DEFAULT_TRIM_OPTIONS, maxLines: 5, direction: "head" })).toEqual({
      headDrop: 2,
      tailDrop: 0,
      anchor: 12,
    });
  });

  it("tail over limit -> drops tail, anchor unchanged", () => {
    expect(planTrim(window(7), { ...DEFAULT_TRIM_OPTIONS, maxLines: 5, direction: "tail" })).toEqual({
      headDrop: 0,
      tailDrop: 2,
      anchor: 10,
    });
  });

  it("both over limit -> 3:7 head/tail drop", () => {
    expect(planTrim(window(20), { ...DEFAULT_TRIM_OPTIONS, maxLines: 10 })).toEqual({
      headDrop: 3,
      tailDrop: 7,
      anchor: 13,
    });
  });

  it("both 1 row over -> headDrop=0, all tail", () => {
    expect(planTrim(window(11), { ...DEFAULT_TRIM_OPTIONS, maxLines: 10 })).toEqual({
      headDrop: 0,
      tailDrop: 1,
      anchor: 10,
    });
  });

  it("both headRatio=0 -> all tail", () => {
    expect(planTrim(window(10), { ...DEFAULT_TRIM_OPTIONS, maxLines: 5, headRatio: 0, tailRatio: 1 })).toEqual({
      headDrop: 0,
      tailDrop: 5,
      anchor: 10,
    });
  });

  it("both tailRatio=0 -> all head", () => {
    expect(planTrim(window(10), { ...DEFAULT_TRIM_OPTIONS, maxLines: 5, headRatio: 1, tailRatio: 0 })).toEqual({
      headDrop: 5,
      tailDrop: 0,
      anchor: 15,
    });
  });

  it("both 1:1 -> split evenly, remainder to tail", () => {
    expect(planTrim(window(10), { ...DEFAULT_TRIM_OPTIONS, maxLines: 5, headRatio: 1, tailRatio: 1 })).toEqual({
      headDrop: 2,
      tailDrop: 3,
      anchor: 12,
    });
  });

  it("both ratios 0 -> falls back to head only, no NaN", () => {
    const r = planTrim(window(10), { ...DEFAULT_TRIM_OPTIONS, maxLines: 5, headRatio: 0, tailRatio: 0 });
    expect(r).toEqual({ headDrop: 5, tailDrop: 0, anchor: 15 });
    expect(Number.isNaN(r.anchor)).toBe(false);
  });
});

describe("planAppend", () => {
  const state = { lines: [line("l10"), line("l11"), line("l12"), line("l13"), line("l14")], anchor: 10 };

  it("empty page -> none", () => {
    expect(planAppend(state, slice(15, []))).toEqual({ kind: "none" });
  });

  it("start before window -> reload", () => {
    expect(planAppend(state, slice(9, ["x"]))).toEqual({ kind: "reload" });
  });

  it("contiguous (anchor = curEnd+1) -> append", () => {
    const page = slice(15, ["l15", "l16"]);
    expect(planAppend(state, page)).toEqual({ kind: "append", added: page.lines });
  });

  it("gap (anchor > curEnd+1) -> reload", () => {
    expect(planAppend(state, slice(16, ["x"]))).toEqual({ kind: "reload" });
  });

  it("full overlap -> replace with no added", () => {
    const page = slice(12, ["x12", "x13", "x14"]);
    expect(planAppend(state, page)).toEqual({ kind: "replace", dstStart: 2, overlap: page.lines, added: [] });
  });

  it("overlap + new -> replace overlap and append", () => {
    const page = slice(12, ["x12", "x13", "x14", "l15"]);
    expect(planAppend(state, page)).toEqual({
      kind: "replace",
      dstStart: 2,
      overlap: [line("x12"), line("x13"), line("x14")],
      added: [line("l15")],
    });
  });

  it("anchor = curEnd -> replaces last row", () => {
    const page = slice(14, ["x14", "l15"]);
    expect(planAppend(state, page)).toEqual({
      kind: "replace",
      dstStart: 4,
      overlap: [line("x14")],
      added: [line("l15")],
    });
  });

  it("page encloses window -> replace all and append", () => {
    const page = slice(10, ["x10", "x11", "x12", "x13", "x14", "l15", "l16"]);
    expect(planAppend(state, page)).toEqual({
      kind: "replace",
      dstStart: 0,
      overlap: [line("x10"), line("x11"), line("x12"), line("x13"), line("x14")],
      added: [line("l15"), line("l16")],
    });
  });

  it("empty window, anchor=1 first page -> append", () => {
    const empty = { lines: [], anchor: 1 };
    expect(planAppend(empty, slice(1, ["a"]))).toEqual({ kind: "append", added: [line("a")] });
  });

  it("single-row window contiguous -> append", () => {
    const single = { lines: [line("l1")], anchor: 1 };
    expect(planAppend(single, slice(2, ["l2"]))).toEqual({ kind: "append", added: [line("l2")] });
  });
});

describe("planPrepend", () => {
  const state = { lines: [line("l10"), line("l11"), line("l12"), line("l13"), line("l14")], anchor: 10 };

  it("empty page -> none", () => {
    expect(planPrepend(state, slice(5, []))).toBeUndefined();
  });

  it("contiguous (pageEnd = anchor-1) -> prepend all", () => {
    const page = slice(5, ["l5", "l6", "l7", "l8", "l9"]);
    expect(planPrepend(state, page)).toEqual({ lines: page.lines, anchor: 5 });
  });

  it("gap (pageEnd < anchor-1) -> still prepend all", () => {
    const page = slice(5, ["l5", "l6", "l7"]);
    expect(planPrepend(state, page)).toEqual({ lines: page.lines, anchor: 5 });
  });

  it("overlap -> drops overlapping rows, prepends earlier", () => {
    const page = slice(5, ["l5", "l6", "l7", "l8", "l9", "l10", "l11"]);
    expect(planPrepend(state, page)).toEqual({
      lines: [line("l5"), line("l6"), line("l7"), line("l8"), line("l9")],
      anchor: 5,
    });
  });

  it("anchor >= window anchor -> none", () => {
    expect(planPrepend(state, slice(10, ["x10", "x11"]))).toBeUndefined();
    expect(planPrepend(state, slice(15, ["x15"]))).toBeUndefined();
  });

  it("empty window -> none", () => {
    const empty = { lines: [], anchor: 1 };
    expect(planPrepend(empty, slice(1, ["a"]))).toBeUndefined();
  });

  it("single-row window contiguous -> prepend", () => {
    const single = { lines: [line("l5")], anchor: 5 };
    expect(planPrepend(single, slice(4, ["l4"]))).toEqual({ lines: [line("l4")], anchor: 4 });
  });
});

describe("reduceMeta", () => {
  const page = slice(1, [], { total: 100, finished: false, before: 50 });

  it("replace / prepend -> uses page before", () => {
    expect(reduceMeta(42, page, "replace")).toEqual({ total: 100, finished: false, before: 50 });
    expect(reduceMeta(42, page, "prepend")).toEqual({ total: 100, finished: false, before: 50 });
  });

  it("append -> keeps current before", () => {
    expect(reduceMeta(42, page, "append")).toEqual({ total: 100, finished: false, before: 42 });
  });

  it("append with null current -> keeps null", () => {
    expect(reduceMeta(null, page, "append")).toEqual({ total: 100, finished: false, before: null });
  });

  it("finished / total always use page values", () => {
    expect(reduceMeta(1, slice(1, [], { total: 99, finished: true }), "append")).toEqual({
      total: 99,
      finished: true,
      before: 1,
    });
  });
});

describe("traceBufferCore", () => {
  it("starts as empty window", () => {
    const core = new TraceBufferCore();
    expect(core.lines).toEqual([]);
    expect(core.anchor).toBe(1);
    expect(core.before).toBeNull();
    expect(core.total).toBe(0);
    expect(core.finished).toBe(false);
    expect(core.rev).toBe(0);
  });

  it("replace applies snapshot: full swap, before update, cleared tail-trim", () => {
    const core = new TraceBufferCore();
    core.apply(slice(5, ["a\n", "b\n"], { total: 20, finished: false, before: 4 }), "replace", true);
    expect(core.lines).toEqual([line("a\n"), line("b\n")]);
    expect(core.anchor).toBe(5);
    expect(core.before).toBe(4);
    expect(core.total).toBe(20);
    expect(core.finished).toBe(false);
  });

  it("contiguous append pushes in place, keeps cursor", () => {
    const core = new TraceBufferCore();
    core.apply(slice(1, ["a\n", "b\n"], { total: 10 }), "replace", true);
    const refBefore = core.lines;
    const r = core.apply(slice(3, ["c\n", "d\n"], { total: 10 }), "append", true);
    expect(r).toEqual({ reload: false, tailDrop: 0 });
    expect(core.lines).toBe(refBefore);
    expect(core.lines.map(l => l.text)).toEqual(["a\n", "b\n", "c\n", "d\n"]);
  });

  it("overlapping append replaces array", () => {
    const core = new TraceBufferCore();
    core.apply(slice(1, ["a\n", "b\n", "c\n"]), "replace", true);
    const refBefore = core.lines;
    core.apply(slice(2, ["B\n", "c\n"], { total: 3 }), "append", true);
    expect(core.lines).not.toBe(refBefore);
    expect(core.lines.map(l => l.text)).toEqual(["a\n", "B\n", "c\n"]);
  });

  it("append gap -> reload without state change", () => {
    const core = new TraceBufferCore();
    core.apply(slice(1, ["a\n", "b\n"], { total: 2, before: null }), "replace", true);
    const snapshot = { rev: core.rev, anchor: core.anchor, lines: core.lines, total: core.total };
    const r = core.apply(slice(5, ["x\n"], { total: 99 }), "append", true);
    expect(r).toEqual({ reload: true, tailDrop: 0 });
    expect(core.rev).toBe(snapshot.rev);
    expect(core.anchor).toBe(snapshot.anchor);
    expect(core.lines).toBe(snapshot.lines);
    expect(core.total).toBe(snapshot.total);
  });

  it("append empty page -> reduces meta only", () => {
    const core = new TraceBufferCore();
    core.apply(slice(1, ["a\n", "b\n"], { total: 2 }), "replace", true);
    const refBefore = core.lines;
    const r = core.apply(slice(3, [], { total: 100, finished: true }), "append", true);
    expect(r).toEqual({ reload: false, tailDrop: 0 });
    expect(core.lines).toBe(refBefore);
    expect(core.total).toBe(100);
    expect(core.finished).toBe(true);
  });

  it("followTail over limit -> drops head only", () => {
    const core = new TraceBufferCore({ maxLines: 3 });
    core.apply(slice(1, ["a\n", "b\n", "c\n"]), "replace", true);
    const r = core.apply(slice(4, ["d\n", "e\n"]), "append", true);
    expect(r).toEqual({ reload: false, tailDrop: 0 });
    expect(core.lines.map(l => l.text)).toEqual(["c\n", "d\n", "e\n"]);
    expect(core.anchor).toBe(3);
  });

  it("unfollowed over limit -> trims both ends", () => {
    const core = new TraceBufferCore({ maxLines: 3 });
    core.apply(slice(1, ["a\n", "b\n", "c\n"]), "replace", true);
    const r = core.apply(slice(4, ["d\n", "e\n", "f\n", "g\n"]), "append", false);
    expect(r).toEqual({ reload: false, tailDrop: 3 });
    expect(core.anchor).toBe(2);
    expect(core.lines.length).toBe(3);
  });

  it("prepend unshifts, drops overlap, updates cursor", () => {
    const core = new TraceBufferCore({ maxLines: 100 });
    core.apply(slice(10, ["l10", "l11", "l12"]), "replace", true);
    core.apply(slice(5, ["l5", "l6", "l7", "l8", "l9", "l10", "l11"], { before: 4 }), "prepend", true);
    expect(core.anchor).toBe(5);
    expect(core.before).toBe(4);
    expect(core.lines.map(l => l.text)).toEqual(["l5", "l6", "l7", "l8", "l9", "l10", "l11", "l12"]);
  });

  it("prepend over limit -> drops tail only", () => {
    const core = new TraceBufferCore({ maxLines: 5 });
    core.apply(slice(6, ["l6", "l7", "l8", "l9", "l10"], { total: 10 }), "replace", true);
    const r = core.apply(slice(1, ["l1", "l2", "l3", "l4", "l5"], { before: 0, total: 10 }), "prepend", false);
    expect(r).toEqual({ reload: false, tailDrop: 5 });
    expect(core.anchor).toBe(1);
    expect(core.lines.map(l => l.text)).toEqual(["l1", "l2", "l3", "l4", "l5"]);
  });

  it("before stays at replace value across appends", () => {
    const core = new TraceBufferCore();
    core.apply(slice(10, ["l10", "l11"], { total: 20, before: 9 }), "replace", true);
    core.apply(slice(12, ["l12", "l13"], { total: 20, before: 99 }), "append", true);
    core.apply(slice(14, ["l14"], { total: 20, before: 98 }), "append", true);
    expect(core.before).toBe(9);
  });

  it("rev increments on apply / markFinished / reset", () => {
    const core = new TraceBufferCore();
    let prev = core.rev;
    core.apply(slice(1, ["a\n"]), "replace", true);
    expect(core.rev).toBe(prev + 1);
    prev = core.rev;
    core.apply(slice(2, ["b\n"]), "append", true);
    expect(core.rev).toBe(prev + 1);
    prev = core.rev;
    core.markFinished();
    expect(core.rev).toBe(prev + 1);
    prev = core.rev;
    core.reset();
    expect(core.rev).toBe(prev + 1);
  });

  it("markFinished is idempotent", () => {
    const core = new TraceBufferCore();
    core.markFinished();
    const rev = core.rev;
    core.markFinished();
    expect(core.rev).toBe(rev);
    expect(core.finished).toBe(true);
  });

  it("reset clears window and increments rev", () => {
    const core = new TraceBufferCore();
    core.apply(slice(5, ["a\n", "b\n"], { total: 2 }), "replace", true);
    core.reset();
    expect(core.lines).toEqual([]);
    expect(core.anchor).toBe(1);
    expect(core.before).toBeNull();
    expect(core.total).toBe(0);
    expect(core.finished).toBe(false);
    expect(core.rev).toBeGreaterThan(0);
  });

  it("replace swaps the array", () => {
    const core = new TraceBufferCore();
    core.apply(slice(1, ["a\n", "b\n"]), "replace", true);
    const refBefore = core.lines;
    core.apply(slice(1, ["a\n", "b\n", "c\n"], { total: 3 }), "replace", true);
    expect(core.lines).not.toBe(refBefore);
    expect(core.lines.map(l => l.text)).toEqual(["a\n", "b\n", "c\n"]);
  });

  it("prepend empty page -> before null, rows unchanged, rev up", () => {
    const core = new TraceBufferCore();
    core.apply(slice(1, ["a\n", "b\n"], { total: 2, before: 0 }), "replace", true);
    const refBefore = core.lines;
    const rev = core.rev;
    const r = core.apply(slice(0, [], { total: 2, before: null }), "prepend", true);
    expect(r).toEqual({ reload: false, tailDrop: 0 });
    expect(core.before).toBeNull();
    expect(core.lines).toBe(refBefore);
    expect(core.rev).toBe(rev + 1);
  });

  it("append + trim yields a new array", () => {
    const core = new TraceBufferCore({ maxLines: 3 });
    core.apply(slice(1, ["a\n", "b\n", "c\n"]), "replace", true);
    const refBefore = core.lines;
    core.apply(slice(4, ["d\n", "e\n"]), "append", true);
    expect(core.lines).not.toBe(refBefore);
    expect(core.lines.map(l => l.text)).toEqual(["c\n", "d\n", "e\n"]);
  });

  it("constructor headRatio/tailRatio apply", () => {
    const core = new TraceBufferCore({ maxLines: 4, headRatio: 1, tailRatio: 3 });
    core.apply(slice(1, ["a\n", "b\n", "c\n", "d\n"]), "replace", true);
    const r = core.apply(slice(5, ["e\n", "f\n", "g\n", "h\n"]), "append", false);
    expect(r).toEqual({ reload: false, tailDrop: 3 });
    expect(core.anchor).toBe(2);
    expect(core.lines.length).toBe(4);
  });

  it("change starts as clear", () => {
    expect(new TraceBufferCore().change).toBe("clear");
  });

  it("change: replace -> replace", () => {
    const core = new TraceBufferCore();
    core.apply(slice(1, ["a\n", "b\n"]), "replace", true);
    expect(core.change).toBe("replace");
  });

  it("change: contiguous append -> append", () => {
    const core = new TraceBufferCore();
    core.apply(slice(1, ["a\n", "b\n"], { total: 10 }), "replace", true);
    core.apply(slice(3, ["c\n"], { total: 10 }), "append", true);
    expect(core.change).toBe("append");
  });

  it("change: append with head trim -> trim", () => {
    const core = new TraceBufferCore({ maxLines: 3 });
    core.apply(slice(1, ["a\n", "b\n", "c\n"]), "replace", true);
    core.apply(slice(4, ["d\n", "e\n"]), "append", true);
    expect(core.change).toBe("trim");
  });

  it("change: overlapping append -> replace", () => {
    const core = new TraceBufferCore();
    core.apply(slice(1, ["a\n", "b\n", "c\n"]), "replace", true);
    core.apply(slice(2, ["B\n", "c\n"], { total: 3 }), "append", true);
    expect(core.change).toBe("replace");
  });

  it("change: empty append -> none", () => {
    const core = new TraceBufferCore();
    core.apply(slice(1, ["a\n", "b\n"], { total: 2 }), "replace", true);
    core.apply(slice(3, [], { total: 100, finished: true }), "append", true);
    expect(core.change).toBe("none");
  });

  it("change: prepend -> prepend", () => {
    const core = new TraceBufferCore({ maxLines: 100 });
    core.apply(slice(10, ["l10", "l11"]), "replace", true);
    core.apply(slice(5, ["l5", "l6", "l7", "l8", "l9"], { before: 4 }), "prepend", true);
    expect(core.change).toBe("prepend");
  });

  it("change: empty prepend -> none", () => {
    const core = new TraceBufferCore();
    core.apply(slice(1, ["a\n", "b\n"], { total: 2 }), "replace", true);
    core.apply(slice(0, [], { total: 2, before: null }), "prepend", true);
    expect(core.change).toBe("none");
  });

  it("change: markFinished -> none", () => {
    const core = new TraceBufferCore();
    core.markFinished();
    expect(core.change).toBe("none");
  });

  it("change: reset -> clear", () => {
    const core = new TraceBufferCore();
    core.apply(slice(1, ["a\n"]), "replace", true);
    core.reset();
    expect(core.change).toBe("clear");
  });

  it("change: reload short-circuit keeps previous value", () => {
    const core = new TraceBufferCore();
    core.apply(slice(1, ["a\n", "b\n"], { total: 2 }), "replace", true);
    expect(core.change).toBe("replace");
    core.apply(slice(5, ["x\n"], { total: 99 }), "append", true);
    expect(core.change).toBe("replace");
  });
});
