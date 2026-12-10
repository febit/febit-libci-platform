/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { RouteLocationRaw } from "vue-router";
import { resolveInAppPath } from "@/shared/utils/navigation";

/** Every sign-in redirect goes through here, so the return target is sanitized in one place. */
export function loginRoute(from?: string): RouteLocationRaw {
  const redirect = from == null ? null : resolveInAppPath(from);
  return redirect ? { name: "login", query: { redirect } } : { name: "login" };
}
