/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { AxiosInstance } from "axios";

let httpInstance: AxiosInstance | undefined;

export function setAxiosInstance(instance: AxiosInstance): void {
  httpInstance = instance;
}

export function getAxiosInstance(): AxiosInstance {
  if (!httpInstance) {
    throw new Error("[http/client] Axios instance not initialized; call setAxiosInstance() at bootstrap");
  }
  return httpInstance;
}
