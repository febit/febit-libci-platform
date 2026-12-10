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

  it("未超限 → 不裁剪", () => {
    expect(planTrim(window(2), { ...DEFAULT_TRIM_OPTIONS, maxLines: 5 })).toEqual({
      headDrop: 0,
      tailDrop: 0,
      anchor: 10,
    });
  });

  it("恰好等于上限 → 不裁剪", () => {
    expect(planTrim(window(3), { ...DEFAULT_TRIM_OPTIONS, maxLines: 3 })).toEqual({
      headDrop: 0,
      tailDrop: 0,
      anchor: 10,
    });
  });

  it("head 方向超限 → 仅掐头，anchor 前移 overflow", () => {
    expect(planTrim(window(7), { ...DEFAULT_TRIM_OPTIONS, maxLines: 5, direction: "head" })).toEqual({
      headDrop: 2,
      tailDrop: 0,
      anchor: 12,
    });
  });

  it("tail 方向超限 → 仅掐尾，anchor 不变", () => {
    expect(planTrim(window(7), { ...DEFAULT_TRIM_OPTIONS, maxLines: 5, direction: "tail" })).toEqual({
      headDrop: 0,
      tailDrop: 2,
      anchor: 10,
    });
  });

  it("both 方向超限 → 按 3:7 掐头尾", () => {
    expect(planTrim(window(20), { ...DEFAULT_TRIM_OPTIONS, maxLines: 10 })).toEqual({
      headDrop: 3,
      tailDrop: 7,
      anchor: 13,
    });
  });

  it("both 方向超限 1 行 → headDrop=0 全掐尾", () => {
    expect(planTrim(window(11), { ...DEFAULT_TRIM_OPTIONS, maxLines: 10 })).toEqual({
      headDrop: 0,
      tailDrop: 1,
      anchor: 10,
    });
  });

  it("both 方向 headRatio=0 → 全掐尾", () => {
    expect(planTrim(window(10), { ...DEFAULT_TRIM_OPTIONS, maxLines: 5, headRatio: 0, tailRatio: 1 })).toEqual({
      headDrop: 0,
      tailDrop: 5,
      anchor: 10,
    });
  });

  it("both 方向 tailRatio=0 → 全掐头", () => {
    expect(planTrim(window(10), { ...DEFAULT_TRIM_OPTIONS, maxLines: 5, headRatio: 1, tailRatio: 0 })).toEqual({
      headDrop: 5,
      tailDrop: 0,
      anchor: 15,
    });
  });

  it("both 方向 headRatio:tailRatio=1:1 → 平分（余数归 tail）", () => {
    expect(planTrim(window(10), { ...DEFAULT_TRIM_OPTIONS, maxLines: 5, headRatio: 1, tailRatio: 1 })).toEqual({
      headDrop: 2,
      tailDrop: 3,
      anchor: 12,
    });
  });

  it("both 方向 headRatio=tailRatio=0（非法配置）→ 退化为仅掐头，不产生 NaN", () => {
    const r = planTrim(window(10), { ...DEFAULT_TRIM_OPTIONS, maxLines: 5, headRatio: 0, tailRatio: 0 });
    expect(r).toEqual({ headDrop: 5, tailDrop: 0, anchor: 15 });
    expect(Number.isNaN(r.anchor)).toBe(false);
  });
});

describe("planAppend", () => {
  const state = { lines: [line("l10"), line("l11"), line("l12"), line("l13"), line("l14")], anchor: 10 };

  it("空页 → none", () => {
    expect(planAppend(state, slice(15, []))).toEqual({ kind: "none" });
  });

  it("起始行落在窗口之前（越界）→ reload", () => {
    expect(planAppend(state, slice(9, ["x"]))).toEqual({ kind: "reload" });
  });

  it("衔接（anchor = curEnd+1）→ append", () => {
    const page = slice(15, ["l15", "l16"]);
    expect(planAppend(state, page)).toEqual({ kind: "append", added: page.lines });
  });

  it("缺口（anchor > curEnd+1）→ reload", () => {
    expect(planAppend(state, slice(16, ["x"]))).toEqual({ kind: "reload" });
  });

  it("完全重叠（页区间被窗口包含）→ replace 无新增", () => {
    const page = slice(12, ["x12", "x13", "x14"]);
    expect(planAppend(state, page)).toEqual({ kind: "replace", dstStart: 2, overlap: page.lines, added: [] });
  });

  it("重叠 + 新增（页区间跨过窗口末尾）→ replace 替换重叠区并追加", () => {
    const page = slice(12, ["x12", "x13", "x14", "l15"]);
    expect(planAppend(state, page)).toEqual({
      kind: "replace",
      dstStart: 2,
      overlap: [line("x12"), line("x13"), line("x14")],
      added: [line("l15")],
    });
  });

  it("anchor = curEnd（仅末行重叠）→ replace 末行", () => {
    const page = slice(14, ["x14", "l15"]);
    expect(planAppend(state, page)).toEqual({
      kind: "replace",
      dstStart: 4,
      overlap: [line("x14")],
      added: [line("l15")],
    });
  });

  it("页区间完全包围窗口 → replace 覆盖全部 + 追加", () => {
    const page = slice(10, ["x10", "x11", "x12", "x13", "x14", "l15", "l16"]);
    expect(planAppend(state, page)).toEqual({
      kind: "replace",
      dstStart: 0,
      overlap: [line("x10"), line("x11"), line("x12"), line("x13"), line("x14")],
      added: [line("l15"), line("l16")],
    });
  });

  it("空窗口：anchor=1 时首页衔接 → append", () => {
    const empty = { lines: [], anchor: 1 };
    expect(planAppend(empty, slice(1, ["a"]))).toEqual({ kind: "append", added: [line("a")] });
  });

  it("单行窗口衔接 → append", () => {
    const single = { lines: [line("l1")], anchor: 1 };
    expect(planAppend(single, slice(2, ["l2"]))).toEqual({ kind: "append", added: [line("l2")] });
  });
});

describe("planPrepend", () => {
  const state = { lines: [line("l10"), line("l11"), line("l12"), line("l13"), line("l14")], anchor: 10 };

  it("空页 → none", () => {
    expect(planPrepend(state, slice(5, []))).toBeUndefined();
  });

  it("衔接（pageEnd = anchor-1）→ 全部 prepend", () => {
    const page = slice(5, ["l5", "l6", "l7", "l8", "l9"]);
    expect(planPrepend(state, page)).toEqual({ lines: page.lines, anchor: 5 });
  });

  it("缺口（pageEnd < anchor-1）→ 仍全部 prepend", () => {
    const page = slice(5, ["l5", "l6", "l7"]);
    expect(planPrepend(state, page)).toEqual({ lines: page.lines, anchor: 5 });
  });

  it("重叠（pageEnd >= anchor）→ 丢弃重叠行，仅 prepend 更早部分", () => {
    const page = slice(5, ["l5", "l6", "l7", "l8", "l9", "l10", "l11"]);
    expect(planPrepend(state, page)).toEqual({
      lines: [line("l5"), line("l6"), line("l7"), line("l8"), line("l9")],
      anchor: 5,
    });
  });

  it("anchor >= 窗口 anchor（整页在窗口内/后）→ none", () => {
    expect(planPrepend(state, slice(10, ["x10", "x11"]))).toBeUndefined();
    expect(planPrepend(state, slice(15, ["x15"]))).toBeUndefined();
  });

  it("空窗口 → none（无更早历史）", () => {
    const empty = { lines: [], anchor: 1 };
    expect(planPrepend(empty, slice(1, ["a"]))).toBeUndefined();
  });

  it("单行窗口衔接 → prepend", () => {
    const single = { lines: [line("l5")], anchor: 5 };
    expect(planPrepend(single, slice(4, ["l4"]))).toEqual({ lines: [line("l4")], anchor: 4 });
  });
});

describe("reduceMeta", () => {
  const page = slice(1, [], { total: 100, finished: false, before: 50 });

  it("replace / prepend → 采用页 before", () => {
    expect(reduceMeta(42, page, "replace")).toEqual({ total: 100, finished: false, before: 50 });
    expect(reduceMeta(42, page, "prepend")).toEqual({ total: 100, finished: false, before: 50 });
  });

  it("append → 保持 current before 不变", () => {
    expect(reduceMeta(42, page, "append")).toEqual({ total: 100, finished: false, before: 42 });
  });

  it("append 且 current 为 null → 保持 null", () => {
    expect(reduceMeta(null, page, "append")).toEqual({ total: 100, finished: false, before: null });
  });

  it("finished / total 始终采用页值", () => {
    expect(reduceMeta(1, slice(1, [], { total: 99, finished: true }), "append")).toEqual({
      total: 99,
      finished: true,
      before: 1,
    });
  });
});

describe("traceBufferCore", () => {
  it("初始为空窗口", () => {
    const core = new TraceBufferCore();
    expect(core.lines).toEqual([]);
    expect(core.anchor).toBe(1);
    expect(core.before).toBeNull();
    expect(core.total).toBe(0);
    expect(core.finished).toBe(false);
    expect(core.rev).toBe(0);
  });

  it("replace 应用快照：整体替换 + before 更新 + 尾裁状态清空", () => {
    const core = new TraceBufferCore();
    core.apply(slice(5, ["a\n", "b\n"], { total: 20, finished: false, before: 4 }), "replace", true);
    expect(core.lines).toEqual([line("a\n"), line("b\n")]);
    expect(core.anchor).toBe(5);
    expect(core.before).toBe(4);
    expect(core.total).toBe(20);
    expect(core.finished).toBe(false);
  });

  it("append 衔接：原地 push（引用不变）+ 游标正确", () => {
    const core = new TraceBufferCore();
    core.apply(slice(1, ["a\n", "b\n"], { total: 10 }), "replace", true);
    const refBefore = core.lines;
    const r = core.apply(slice(3, ["c\n", "d\n"], { total: 10 }), "append", true);
    expect(r).toEqual({ reload: false, tailDrop: 0 });
    expect(core.lines).toBe(refBefore);
    expect(core.lines.map(l => l.text)).toEqual(["a\n", "b\n", "c\n", "d\n"]);
  });

  it("append 重叠：整体替换（引用变化）", () => {
    const core = new TraceBufferCore();
    core.apply(slice(1, ["a\n", "b\n", "c\n"]), "replace", true);
    const refBefore = core.lines;
    core.apply(slice(2, ["B\n", "c\n"], { total: 3 }), "append", true);
    expect(core.lines).not.toBe(refBefore);
    expect(core.lines.map(l => l.text)).toEqual(["a\n", "B\n", "c\n"]);
  });

  it("append 缺口 → reload 且不改任何状态", () => {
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

  it("append 空页：仅元数据归约，行不变，引用不变", () => {
    const core = new TraceBufferCore();
    core.apply(slice(1, ["a\n", "b\n"], { total: 2 }), "replace", true);
    const refBefore = core.lines;
    const r = core.apply(slice(3, [], { total: 100, finished: true }), "append", true);
    expect(r).toEqual({ reload: false, tailDrop: 0 });
    expect(core.lines).toBe(refBefore);
    expect(core.total).toBe(100);
    expect(core.finished).toBe(true);
  });

  it("append 超限（followTail）→ 仅掐头，尾裁状态不变，anchor 前移", () => {
    const core = new TraceBufferCore({ maxLines: 3 });
    core.apply(slice(1, ["a\n", "b\n", "c\n"]), "replace", true);
    const r = core.apply(slice(4, ["d\n", "e\n"]), "append", true);
    expect(r).toEqual({ reload: false, tailDrop: 0 });
    expect(core.lines.map(l => l.text)).toEqual(["c\n", "d\n", "e\n"]);
    expect(core.anchor).toBe(3);
  });

  it("append 超限（脱离跟随）→ 头尾同裁", () => {
    const core = new TraceBufferCore({ maxLines: 3 });
    core.apply(slice(1, ["a\n", "b\n", "c\n"]), "replace", true);
    const r = core.apply(slice(4, ["d\n", "e\n", "f\n", "g\n"]), "append", false);
    expect(r).toEqual({ reload: false, tailDrop: 3 });
    expect(core.anchor).toBe(2);
    expect(core.lines.length).toBe(3);
  });

  it("prepend 正常：unshift + 去重叠 + 游标更新", () => {
    const core = new TraceBufferCore({ maxLines: 100 });
    core.apply(slice(10, ["l10", "l11", "l12"]), "replace", true);
    core.apply(slice(5, ["l5", "l6", "l7", "l8", "l9", "l10", "l11"], { before: 4 }), "prepend", true);
    expect(core.anchor).toBe(5);
    expect(core.before).toBe(4);
    expect(core.lines.map(l => l.text)).toEqual(["l5", "l6", "l7", "l8", "l9", "l10", "l11", "l12"]);
  });

  it("prepend 超限 → 仅掐尾（保留刚翻入的更早历史，而非白翻）", () => {
    const core = new TraceBufferCore({ maxLines: 5 });
    core.apply(slice(6, ["l6", "l7", "l8", "l9", "l10"], { total: 10 }), "replace", true);
    const r = core.apply(slice(1, ["l1", "l2", "l3", "l4", "l5"], { before: 0, total: 10 }), "prepend", false);
    expect(r).toEqual({ reload: false, tailDrop: 5 });
    expect(core.anchor).toBe(1);
    expect(core.lines.map(l => l.text)).toEqual(["l1", "l2", "l3", "l4", "l5"]);
  });

  it("append 多次：before 游标保持 replace 时的值不变", () => {
    const core = new TraceBufferCore();
    core.apply(slice(10, ["l10", "l11"], { total: 20, before: 9 }), "replace", true);
    core.apply(slice(12, ["l12", "l13"], { total: 20, before: 99 }), "append", true);
    core.apply(slice(14, ["l14"], { total: 20, before: 98 }), "append", true);
    expect(core.before).toBe(9);
  });

  it("rev 每次 apply / markFinished / reset 都递增", () => {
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

  it("markFinished 幂等：已终态时重复调用不再递增 rev", () => {
    const core = new TraceBufferCore();
    core.markFinished();
    const rev = core.rev;
    core.markFinished();
    expect(core.rev).toBe(rev);
    expect(core.finished).toBe(true);
  });

  it("reset：清空窗口并递增 rev", () => {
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

  it("replace 是整体替换（引用变化）", () => {
    const core = new TraceBufferCore();
    core.apply(slice(1, ["a\n", "b\n"]), "replace", true);
    const refBefore = core.lines;
    core.apply(slice(1, ["a\n", "b\n", "c\n"], { total: 3 }), "replace", true);
    expect(core.lines).not.toBe(refBefore);
    expect(core.lines.map(l => l.text)).toEqual(["a\n", "b\n", "c\n"]);
  });

  it("prepend 空页（到顶）→ before 更新为 null、行不变、rev 递增", () => {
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

  it("append 衔接 + followTail 超限 → trim 产生新引用（区别于无超限的原地 push）", () => {
    const core = new TraceBufferCore({ maxLines: 3 });
    core.apply(slice(1, ["a\n", "b\n", "c\n"]), "replace", true);
    const refBefore = core.lines;
    core.apply(slice(4, ["d\n", "e\n"]), "append", true);
    expect(core.lines).not.toBe(refBefore);
    expect(core.lines.map(l => l.text)).toEqual(["c\n", "d\n", "e\n"]);
  });

  it("构造器 headRatio/tailRatio 自定义生效", () => {
    const core = new TraceBufferCore({ maxLines: 4, headRatio: 1, tailRatio: 3 });
    core.apply(slice(1, ["a\n", "b\n", "c\n", "d\n"]), "replace", true);
    const r = core.apply(slice(5, ["e\n", "f\n", "g\n", "h\n"]), "append", false);
    expect(r).toEqual({ reload: false, tailDrop: 3 });
    expect(core.anchor).toBe(2);
    expect(core.lines.length).toBe(4);
  });

  it("change：初始为 clear", () => {
    expect(new TraceBufferCore().change).toBe("clear");
  });

  it("change：replace → replace", () => {
    const core = new TraceBufferCore();
    core.apply(slice(1, ["a\n", "b\n"]), "replace", true);
    expect(core.change).toBe("replace");
  });

  it("change：append 衔接（无裁剪）→ append", () => {
    const core = new TraceBufferCore();
    core.apply(slice(1, ["a\n", "b\n"], { total: 10 }), "replace", true);
    core.apply(slice(3, ["c\n"], { total: 10 }), "append", true);
    expect(core.change).toBe("append");
  });

  it("change：append 衔接 + 超限掐头 → trim", () => {
    const core = new TraceBufferCore({ maxLines: 3 });
    core.apply(slice(1, ["a\n", "b\n", "c\n"]), "replace", true);
    core.apply(slice(4, ["d\n", "e\n"]), "append", true);
    expect(core.change).toBe("trim");
  });

  it("change：append 重叠替换 → replace", () => {
    const core = new TraceBufferCore();
    core.apply(slice(1, ["a\n", "b\n", "c\n"]), "replace", true);
    core.apply(slice(2, ["B\n", "c\n"], { total: 3 }), "append", true);
    expect(core.change).toBe("replace");
  });

  it("change：append 空页 → none", () => {
    const core = new TraceBufferCore();
    core.apply(slice(1, ["a\n", "b\n"], { total: 2 }), "replace", true);
    core.apply(slice(3, [], { total: 100, finished: true }), "append", true);
    expect(core.change).toBe("none");
  });

  it("change：prepend → prepend", () => {
    const core = new TraceBufferCore({ maxLines: 100 });
    core.apply(slice(10, ["l10", "l11"]), "replace", true);
    core.apply(slice(5, ["l5", "l6", "l7", "l8", "l9"], { before: 4 }), "prepend", true);
    expect(core.change).toBe("prepend");
  });

  it("change：prepend 空页（到顶）→ none", () => {
    const core = new TraceBufferCore();
    core.apply(slice(1, ["a\n", "b\n"], { total: 2 }), "replace", true);
    core.apply(slice(0, [], { total: 2, before: null }), "prepend", true);
    expect(core.change).toBe("none");
  });

  it("change：markFinished → none", () => {
    const core = new TraceBufferCore();
    core.markFinished();
    expect(core.change).toBe("none");
  });

  it("change：reset → clear", () => {
    const core = new TraceBufferCore();
    core.apply(slice(1, ["a\n"]), "replace", true);
    core.reset();
    expect(core.change).toBe("clear");
  });

  it("change：reload 短路不改 change（保持上次值）", () => {
    const core = new TraceBufferCore();
    core.apply(slice(1, ["a\n", "b\n"], { total: 2 }), "replace", true);
    expect(core.change).toBe("replace");
    core.apply(slice(5, ["x\n"], { total: 99 }), "append", true);
    expect(core.change).toBe("replace");
  });
});
