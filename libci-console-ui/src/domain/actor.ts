/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */

/**
 * Scope of a subject identity string `<scope>:<code>`, i.e. the lowercase form of a token kind.
 *
 * <p>A `*_by` row carries the scope and may name a machine token (`runner:7`) that wrote the row; a snapshot row
 * carries only `actor_type`, whose values are the attribution termini. The two vocabularies overlap on the account
 * and external subjects only, so each side keeps its own badge table.
 */
const SCOPES = ["user", "bot", "runner", "internal", "git_webhook", "external"] as const;

export type ActorScope = (typeof SCOPES)[number];

const SCOPE_SET: ReadonlySet<string> = new Set(SCOPES);

export function actorScopeOf(identity?: string | null): ActorScope | null {
  const raw = (identity ?? "").trim();
  if (!raw) {
    return null;
  }
  const at = raw.indexOf(":");
  if (at <= 0) {
    return null;
  }
  const scope = raw.slice(0, at);
  // A job token's subject is a runner scoped to one job; converge its scope onto `runner`.
  if (scope === "runner_job") {
    return "runner";
  }
  return SCOPE_SET.has(scope) ? (scope as ActorScope) : null;
}

/**
 * Account id encoded in an identity string (`user:<id>` / `bot:<id>`), or `null` when the identity is not an
 * account (runner, internal, external, …) or has no numeric code.
 */
export function actorIdOf(identity?: string | null): number | null {
  const scope = actorScopeOf(identity);
  if (scope !== "user" && scope !== "bot") {
    return null;
  }
  const at = (identity ?? "").indexOf(":");
  if (at <= 0) {
    return null;
  }
  const id = Number((identity ?? "").slice(at + 1).trim());
  return Number.isInteger(id) ? id : null;
}
