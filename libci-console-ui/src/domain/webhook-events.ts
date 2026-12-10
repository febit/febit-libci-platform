/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { GitEventKind } from "@/api/schema";

export const MERGE_REQUEST_BOX = "merge_request_opened";

type EventBox = "push" | "tag_created" | "tag_removed" | typeof MERGE_REQUEST_BOX;

// Contract: every wire action must pick a checkbox here; `null` means the form cannot express it.
const BOX_OF_ACTION: Record<GitEventKind, EventBox | null> = {
  push: "push",
  tag_created: "tag_created",
  tag_removed: "tag_removed",
  merge_request_opened: MERGE_REQUEST_BOX,
  merge_request_updated: MERGE_REQUEST_BOX,
  merge_request_merged: MERGE_REQUEST_BOX,
  command: null,
};

export const WEBHOOK_EVENT_BOXES: readonly EventBox[] = [
  ...new Set(Object.values(BOX_OF_ACTION).filter((box): box is EventBox => box != null)),
];

export const WEBHOOK_EVENT_LABELS = {
  push: "entity.webhook.props.eventOptions.push.label",
  tag_created: "entity.webhook.props.eventOptions.tag.label",
  tag_removed: "entity.webhook.props.eventOptions.tagRemoved.label",
  [MERGE_REQUEST_BOX]: "entity.webhook.props.eventOptions.mergeRequest.label",
} as const satisfies Record<EventBox, string>;

export const WEBHOOK_EVENT_OPTIONS = WEBHOOK_EVENT_BOXES.map(value => ({
  value,
  label: WEBHOOK_EVENT_LABELS[value],
}));

export const MERGE_REQUEST_ACTIONS: readonly GitEventKind[] = (Object.keys(BOX_OF_ACTION) as GitEventKind[]).filter(
  action => BOX_OF_ACTION[action] === MERGE_REQUEST_BOX,
);

// Unknown actions are kept rather than dropped: merge_request_* folds into the MR box,
// anything else (including command) stays its own box.
function boxOf(action: string): string {
  const box = BOX_OF_ACTION[action as GitEventKind];
  if (box != null) {
    return box;
  }
  return action.startsWith("merge_request_") ? MERGE_REQUEST_BOX : action;
}

function isMergeRequest(action: string): boolean {
  return boxOf(action) === MERGE_REQUEST_BOX;
}

export function eventBoxesOf(events: readonly GitEventKind[]): string[] {
  const boxes = events.filter(action => !isMergeRequest(action)).map(action => boxOf(action));
  if (events.some(isMergeRequest)) {
    boxes.push(MERGE_REQUEST_BOX);
  }
  return boxes;
}

export function withEventBoxes(events: readonly GitEventKind[], boxes: readonly (string | number)[]): GitEventKind[] {
  const picked = boxes.map(String) as GitEventKind[];
  const known = new Set<string>(WEBHOOK_EVENT_BOXES);
  const preserved = events.filter(action => !known.has(action) && !isMergeRequest(action));

  const next: GitEventKind[] = picked.filter(action => !isMergeRequest(action));
  if (picked.includes(MERGE_REQUEST_BOX)) {
    const kept = events.filter(isMergeRequest);
    next.push(...(kept.length > 0 ? kept : MERGE_REQUEST_ACTIONS));
  }
  next.push(...preserved);
  return next;
}
