/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { GitEventKind } from "@/api/schema";
import { describe, expect, it } from "vitest";
import { eventBoxesOf, MERGE_REQUEST_ACTIONS, MERGE_REQUEST_BOX, withEventBoxes } from "./webhook-events";

const events = (...items: GitEventKind[]) => items;

describe("domain/webhook-events (event checkbox mapping)", () => {
  it("any merge_request event -> one checkbox representative", () => {
    expect(eventBoxesOf(events("push", "merge_request_merged"))).toEqual(["push", MERGE_REQUEST_BOX]);
    expect(eventBoxesOf(events("merge_request_updated"))).toEqual([MERGE_REQUEST_BOX]);
    expect(eventBoxesOf(events())).toEqual([]);
  });

  it("existing MR subset is not widened on edit", () => {
    // Only merged is subscribed: ticking the box and saving must not widen it to all three.
    expect(withEventBoxes(events("merge_request_merged"), [MERGE_REQUEST_BOX])).toEqual(["merge_request_merged"]);
  });

  it("newly checked MR -> expands to three actions", () => {
    expect(withEventBoxes(events(), [MERGE_REQUEST_BOX])).toEqual([...MERGE_REQUEST_ACTIONS]);
  });

  it("unchecking -> removes all MR events", () => {
    expect(withEventBoxes(events(...MERGE_REQUEST_ACTIONS), ["push"])).toEqual(["push"]);
  });

  it("events outside the form are kept", () => {
    expect(withEventBoxes(events("push", "command"), ["push", "tag_created"])).toEqual([
      "push",
      "tag_created",
      "command",
    ]);
  });

  it("round trips keep events unchanged", () => {
    const stored = events("push", "command", "merge_request_merged");
    const roundTrip = withEventBoxes(stored, eventBoxesOf(stored));
    expect(new Set(roundTrip)).toEqual(new Set(stored));
  });
});
