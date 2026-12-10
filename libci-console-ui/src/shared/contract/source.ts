/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { AppError } from "./api";

export type ActionHandler = () => Promise<unknown>;

export interface Subscription {
  unsubscribe: () => void;
}

export type SkipToken = typeof SKIP;
export const SKIP: unique symbol = Symbol("source-skip");

export interface Source<T> extends Promise<T> {
  map: <U>(fn: (data: T) => U) => Source<U>;
  filter: (pred: (data: T) => boolean) => Source<T>;
  tap: (fn: (data: T) => void) => Source<T>;
  retry: (times: number) => Source<T>;
  retryWhen: (pred: (err: AppError) => boolean) => Source<T>;
  timeout: (ms: number) => Source<T>;
  catchError: (fn: (err: AppError) => Source<T> | T | SkipToken) => Source<T>;
  suppress: (flag: boolean) => Source<T>;
  present: (sink: (app: AppError) => void) => Source<T>;
  toStore: <S>(store: S, setter: (s: S, data: T) => void) => Source<T>;
  subscribe: (
    cb: ((data: T) => void) | { next?: (data: T) => void; error?: (err: AppError) => void; complete?: () => void },
  ) => Subscription;
  toPromise: () => Promise<T>;
}
