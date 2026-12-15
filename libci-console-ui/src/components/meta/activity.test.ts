/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { ProjectActivityVO } from "@/api/schema";
import { describe, expect, it } from "vitest";
// Registers the business messages: without them every `enum.*` lookup misses and would only prove a key leak.
import "@/i18n";
import { verbOf } from "@/components/meta/activity";
import { ENUMS } from "@/components/meta/enums";

function activity(type?: string): ProjectActivityVO {
  return { type } as unknown as ProjectActivityVO;
}

describe("meta/activity (project activity verbs)", () => {
  it("no type -> empty string", () => {
    expect(verbOf(activity())).toBe("");
    expect(verbOf(activity(undefined))).toBe("");
  });

  it("unknown type -> keeps original type", () => {
    expect(verbOf(activity("not_a_real_type"))).toBe("not_a_real_type");
  });

  it("known type -> maps to display name via ENUMS", () => {
    const knownType = Object.keys(ENUMS.activityType)[0];
    expect(knownType).toBeDefined();
    const label = verbOf(activity(knownType));
    expect(typeof label).toBe("string");
    expect(label.length).toBeGreaterThan(0);
    expect(label).not.toBe(knownType);
  });
});
