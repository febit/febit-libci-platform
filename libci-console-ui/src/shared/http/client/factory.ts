/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { AxiosInstance } from "axios";
import axios from "axios";
import { transportConfig } from "./config";

export function createAxiosInstance(opts?: { baseURL?: string; timeout?: number }): AxiosInstance {
  return axios.create({
    baseURL: opts?.baseURL ?? transportConfig.baseURL,
    timeout: opts?.timeout ?? transportConfig.timeout,
    // Repeated keys (?ids=a&ids=b) for @RequestParam List<...>.
    paramsSerializer: { indexes: null },
  });
}
