/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { toAuthorizationValue } from "@/shared/auth/authorization";
import { useAuthStore } from "@/stores/auth";

export function buildAuthHeaders(): Record<string, string> {
  const token = useAuthStore().token;
  return token ? { Authorization: toAuthorizationValue(token) } : {};
}
