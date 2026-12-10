/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { AccessVO } from "@/api/schema";
import { logger } from "@/shared/utils/logger";
import type { Brand } from "@/shared/contract";

export type MemberCtx = Brand<{ projectId: string }, "MemberCtx">;
export type MemberCode = Brand<string, "MemberCode">;
export type AdminCode = Brand<string, "AdminCode">;

/** Permission contract: literals only in the flat tables (`ProjScope` / `devkit/permissionCatalog`), elsewhere use `ProjScope.Xxx`. */
export function memberCode(c: string): MemberCode {
  return c.toLowerCase() as MemberCode;
}

export type PermissionCode = MemberCode | AdminCode;

/** Same contract as `memberCode`: use `AdminScope.Xxx`, never a literal. */
export function adminCode(c: string): AdminCode {
  return c.toLowerCase() as AdminCode;
}

export type AccessDecision = true | false | string;

/** ActionButton contract: allow (true) or explain why the higher permission is required. */
export function higherPermissionDecision(allowed: boolean, denyTip: string): AccessDecision {
  return allowed || denyTip;
}

/** Save buttons: permission wins; with permission, require a dirty form or explain why the action is idle. */
export function dirtySaveDecision(permission: AccessDecision, dirty: boolean, noChangesTip: string): AccessDecision {
  return permission !== true ? permission : dirty || noChangesTip;
}

export function toMemberCodes(raw: string[]): MemberCode[] {
  return raw.map(c => memberCode(c.startsWith("perm:") ? c : `perm:${c}`));
}

export function toProjMemberCodes(accesses: AccessVO[]): MemberCode[] {
  const codes: MemberCode[] = [];
  for (const a of accesses) {
    const module = String(a.module ?? "").toUpperCase();
    if (!module) {
      // `project:this::view` matches nothing and silently drops the whole access; surface the bad payload instead.
      logger.warn("permission", "Access entry without module, skipped", { access: a });
      continue;
    }
    codes.push(
      module === "PROJECT"
        ? memberCode(`project:this:${a.value}`)
        : memberCode(`project:this:${module.toLowerCase()}:${a.value}`),
    );
  }
  return codes;
}

/** Project codes all live in the `project:this:` namespace so one lookup matches every writer. */
export function roleToCode(role: string): MemberCode {
  return memberCode(`project:this:role:${role}`);
}

export function filterByPermission<T>(
  items: T[],
  getCode: (item: T) => PermissionCode | PermissionCode[] | string | string[] | undefined,
  can: (code: string) => boolean,
): T[] {
  return items.filter(item => {
    const code = getCode(item);
    if (code == null) {
      return true;
    }
    const codes = Array.isArray(code) ? code : [code];
    return codes.some(c => can(c));
  });
}
