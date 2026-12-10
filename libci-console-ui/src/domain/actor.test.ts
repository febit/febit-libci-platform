/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { describe, expect, it } from "vitest";
import { actorScopeOf } from "./actor";

describe("actorScopeOf", () => {
  it("parses each scope on the first colon", () => {
    expect(actorScopeOf("user:201")).toBe("user");
    expect(actorScopeOf("bot:101")).toBe("bot");
    expect(actorScopeOf("runner:7")).toBe("runner");
    expect(actorScopeOf("runner:77")).toBe("runner");
    expect(actorScopeOf("runner_job:7")).toBe("runner");
    expect(actorScopeOf("internal:0")).toBe("internal");
    expect(actorScopeOf("git_webhook:42")).toBe("git_webhook");
    expect(actorScopeOf("external:alice")).toBe("external");
  });

  it("does not reinterpret legacy prefixes", () => {
    expect(actorScopeOf("repo:123e4567-e89b-12d3-a456-426614174000")).toBeNull();
    expect(actorScopeOf("account:201")).toBeNull();
  });

  it("returns null for legacy usernames and blanks", () => {
    expect(actorScopeOf("alice")).toBeNull();
    expect(actorScopeOf("")).toBeNull();
    expect(actorScopeOf(undefined)).toBeNull();
  });
});
