/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { ActorType } from "@/api/schema";
import type { ActorScope } from "@/domain/actor";
import { STATUS_COLORS } from "@/shared/utils/statusColors";

export interface ActorScopeBadge {
  labelKey: string;
  color: string;
}

const SCOPE_BADGES: Record<ActorScope, ActorScopeBadge | null> = {
  // A directory user may not be a person; the doc forbids a person/bot badge on it.
  user: null,
  bot: { labelKey: "entity.actor.scope.bot", color: "#7c3aed" },
  runner: { labelKey: "entity.actor.scope.runner", color: "#0891b2" },
  internal: { labelKey: "entity.actor.scope.internal", color: STATUS_COLORS.info },
  git_webhook: { labelKey: "entity.actor.scope.gitWebhook", color: STATUS_COLORS.warning },
  external: { labelKey: "entity.actor.scope.external", color: STATUS_COLORS.neutral },
};

// A `*_by` row carries the scope and may name a machine token; a snapshot row carries only `actor_type`.
// SYSTEM spans machine scopes, and ANONYMOUS has no directory scope, so the badge maps differ from SCOPE_BADGES.
const TYPE_BADGES: Record<ActorType, ActorScopeBadge | null> = {
  USER: null,
  BOT: SCOPE_BADGES.bot,
  EXTERNAL: SCOPE_BADGES.external,
  SYSTEM: SCOPE_BADGES.internal,
  ANONYMOUS: null,
};

export function actorBadgeOf(scope: ActorScope | null): ActorScopeBadge | null {
  return scope ? SCOPE_BADGES[scope] : null;
}

export function actorTypeBadgeOf(actorType?: ActorType | null): ActorScopeBadge | null {
  return actorType ? TYPE_BADGES[actorType] : null;
}
