/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { ProjectVO } from "@/api/schema";
import { describe, expect, it } from "vitest";

import { projectFormsFromBrief } from "@/domain/project";

function brief(over: Partial<ProjectVO> = {}): ProjectVO {
  return { id: 1, fullPath: "s/p", ...over } as unknown as ProjectVO;
}

describe("domain/project.projectFormsFromBrief", () => {
  it("把概要映射为表单种子（头像走专用对话框，不在此处）", () => {
    const seed = projectFormsFromBrief(
      brief({
        name: "X",
        description: "D",
        visibility: "PUBLIC",
        avatarRevision: 3,
      }),
    );
    expect(seed.basic).toEqual({ name: "X", description: "D" });
    expect(seed.visibility).toEqual({ visibility: "PUBLIC" });
  });

  it("缺失字段降级：name/description 空串、visibility PRIVATE", () => {
    const seed = projectFormsFromBrief(brief());
    expect(seed.basic).toEqual({ name: "", description: "" });
    expect(seed.visibility).toEqual({ visibility: "PRIVATE" });
  });
});
