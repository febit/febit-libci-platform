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

describe("meta/activity（项目动态动词）", () => {
  it("无 type → 回退空串", () => {
    expect(verbOf(activity())).toBe("");
    expect(verbOf(activity(undefined))).toBe("");
  });

  it("未知 type → 回退原始 type（不静默丢值）", () => {
    expect(verbOf(activity("not_a_real_type"))).toBe("not_a_real_type");
  });

  it("已知 type → 经 ENUMS 映射出展示名（非裸值）", () => {
    const knownType = Object.keys(ENUMS.activityType)[0];
    expect(knownType).toBeDefined();
    const label = verbOf(activity(knownType));
    expect(typeof label).toBe("string");
    expect(label.length).toBeGreaterThan(0);
    expect(label).not.toBe(knownType);
  });
});
