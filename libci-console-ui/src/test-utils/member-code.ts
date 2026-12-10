/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { MemberCode } from "@/domain/permission";

// Pure cast, preserving case; never delegate to domain/permission's memberCode().
export function asMemberCode(code: string): MemberCode {
  return code as MemberCode;
}
