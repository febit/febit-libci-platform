/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { describe, expect, it } from "vitest";
import { actorBadgeOf, actorTypeBadgeOf } from "@/components/meta/actor";

describe("actorBadgeOf", () => {
  it("keeps a user unbranded", () => {
    expect(actorBadgeOf("user")).toBeNull();
  });

  it("brands the machine and external scopes", () => {
    expect(actorBadgeOf("bot")?.labelKey).toBe("entity.actor.scope.bot");
    expect(actorBadgeOf("runner")?.labelKey).toBe("entity.actor.scope.runner");
    expect(actorBadgeOf("git_webhook")?.labelKey).toBe("entity.actor.scope.gitWebhook");
    expect(actorBadgeOf("external")?.labelKey).toBe("entity.actor.scope.external");
    expect(actorBadgeOf(null)).toBeNull();
  });
});

describe("actorTypeBadgeOf", () => {
  it("brands the automated and external termini", () => {
    expect(actorTypeBadgeOf("BOT")?.labelKey).toBe("entity.actor.scope.bot");
    expect(actorTypeBadgeOf("EXTERNAL")?.labelKey).toBe("entity.actor.scope.external");
  });

  it("brands the system terminus and leaves an anonymous one unbranded", () => {
    expect(actorTypeBadgeOf("SYSTEM")?.labelKey).toBe("entity.actor.scope.internal");
    expect(actorTypeBadgeOf("ANONYMOUS")).toBeNull();
  });

  it("keeps a person and an absent type unbranded", () => {
    expect(actorTypeBadgeOf("USER")).toBeNull();
    expect(actorTypeBadgeOf(null)).toBeNull();
  });
});
