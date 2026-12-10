/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { Source } from "@/shared/source";
import { fromPromise, SourceImpl } from "@/shared/source";
import { vi } from "vitest";

export interface IdRow {
  id: number;
}

export const idRow = (id: number): IdRow => ({ id });

export type CursorAfter = string | number | null;

export interface CursorPlanPage<R> {
  rows: R[];
  nextAfter: CursorAfter;
}

export function pageSource<R>(rows: R[], nextAfter: CursorAfter): Source<{ rows: R[]; nextAfter: CursorAfter }> {
  return fromPromise(Promise.resolve({ rows, nextAfter }));
}

// Reject inside exec (not a pre-rejected Promise) so SourceImpl.subscribe attaches the catch handler
// before the rejection settles — avoids an unhandledRejection that would fail the suite.
export function failingSource<R>(): Source<{ rows: R[]; nextAfter: CursorAfter }> {
  return new SourceImpl<{ rows: R[]; nextAfter: CursorAfter }>(() => Promise.reject(new Error("boom")));
}

// An ordered list of pages keyed by the opaque cursor of the *previous* page: index 0 answers
// after=null (top), each later entry answers the previous entry's nextAfter. A cursor past the list
// (or a closed page) returns an empty, cursor-closed page — so cases never hand-write
// `if (after === "a")` branching or scatter the magic cursor strings.
export function planMock<R>(plan: CursorPlanPage<R>[]): ReturnType<typeof vi.fn> {
  const byAfter = new Map<CursorAfter, CursorPlanPage<R>>();
  let prev: CursorAfter = null;
  for (const p of plan) {
    byAfter.set(prev, p);
    prev = p.nextAfter;
  }
  return vi.fn((q: { after: CursorAfter }) => {
    const p = byAfter.get(q.after) ?? { rows: [], nextAfter: null };
    return pageSource(p.rows, p.nextAfter);
  });
}
