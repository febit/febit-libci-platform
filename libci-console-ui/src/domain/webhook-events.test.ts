/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { GitEventKind } from "@/api/schema";
import { describe, expect, it } from "vitest";
import { eventBoxesOf, MERGE_REQUEST_ACTIONS, MERGE_REQUEST_BOX, withEventBoxes } from "./webhook-events";

const events = (...items: GitEventKind[]) => items;

describe("domain/webhook-events（事件复选框映射）", () => {
  it("任意 merge_request 事件 → 复选框只显示一个代表项", () => {
    expect(eventBoxesOf(events("push", "merge_request_merged"))).toEqual(["push", MERGE_REQUEST_BOX]);
    expect(eventBoxesOf(events("merge_request_updated"))).toEqual([MERGE_REQUEST_BOX]);
    expect(eventBoxesOf(events())).toEqual([]);
  });

  it("已存在的 MR 子集在编辑时不被扩大", () => {
    // Only merged is subscribed: ticking the box and saving must not widen it to all three.
    expect(withEventBoxes(events("merge_request_merged"), [MERGE_REQUEST_BOX])).toEqual(["merge_request_merged"]);
  });

  it("新勾选 MR → 展开成三个动作", () => {
    expect(withEventBoxes(events(), [MERGE_REQUEST_BOX])).toEqual([...MERGE_REQUEST_ACTIONS]);
  });

  it("取消勾选 → 移除全部 MR 事件", () => {
    expect(withEventBoxes(events(...MERGE_REQUEST_ACTIONS), ["push"])).toEqual(["push"]);
  });

  it("表单无法表达的事件被保留（不会被顺手删掉）", () => {
    expect(withEventBoxes(events("push", "command"), ["push", "tag_created"])).toEqual([
      "push",
      "tag_created",
      "command",
    ]);
  });

  it("反复读写不丢事件、不新增事件", () => {
    const stored = events("push", "command", "merge_request_merged");
    const roundTrip = withEventBoxes(stored, eventBoxesOf(stored));
    expect(new Set(roundTrip)).toEqual(new Set(stored));
  });
});
