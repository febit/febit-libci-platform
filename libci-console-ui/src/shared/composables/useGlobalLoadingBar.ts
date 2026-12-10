/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { LoadingBarApi } from "naive-ui";

let api: LoadingBarApi | null = null;

export function registerGlobalLoadingBar(instance: LoadingBarApi): void {
  api = instance;
}

/** The provider may unmount (HMR / layout switch); a stale instance would swallow every later progress bar. */
export function unregisterGlobalLoadingBar(): void {
  api = null;
}

const noop = (): void => {};

const noopApi: LoadingBarApi = {
  start: noop,
  finish: noop,
  error: noop,
  warn: noop,
} as LoadingBarApi;

export function useGlobalLoadingBar(): LoadingBarApi {
  return api ?? noopApi;
}
