/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { ProjectVO } from "@/api/schema";

import { beforeEach, describe, expect, it } from "vitest";
import { useProjectStore } from "@/stores/project";
import { setupPinia } from "@/test-utils/pinia";

function brief(id: number): ProjectVO {
  return { id, spaceId: 1, fullPath: `space/proj-${id}`, name: `proj-${id}` } as ProjectVO;
}

describe("stores/project", () => {
  beforeEach(() => setupPinia());

  it("initFromRoute 设置 projectId / spaceId / name", () => {
    const s = useProjectStore();
    s.initFromRoute(brief(42));
    expect(s.projectId).toBe(42);
    expect(s.spaceId).toBe(1);
    expect(s.name).toBe("proj-42");
  });

  it("reset 清空上下文", () => {
    const s = useProjectStore();
    s.initFromRoute(brief(42));
    s.reset();
    expect(s.projectId).toBeNull();
    expect(s.spaceId).toBeNull();
  });

  it("initFromRoute 缺少 name 时 name 置为 null", () => {
    const s = useProjectStore();
    s.initFromRoute({ id: 7, spaceId: 1, fullPath: "space/p7" } as ProjectVO);
    expect(s.name).toBeNull();
    expect(s.projectId).toBe(7);
  });
});
