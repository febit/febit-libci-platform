/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { Slice } from "@/shared/trace/buffer";

export interface TraceSink {
  onSnapshot: (slice: Slice) => void;
  onSlice: (slice: Slice) => void;
  onFinished: () => void;
  onError: (err: Error) => void;
}

export interface TraceSubscription {
  dispose: () => void;
}

export interface TraceSource {
  subscribe: (sink: TraceSink) => TraceSubscription;

  fetchBefore: (before: number) => Promise<Slice>;

  fetchLatest: () => Promise<Slice>;
}
