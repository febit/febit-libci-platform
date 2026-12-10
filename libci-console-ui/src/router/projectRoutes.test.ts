/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
// @vitest-environment node
import { describe, expect, it } from "vitest";

import {
  projectGitRepoPath,
  projectHomePath,
  projectPipelinePath,
  projectRouteNameOf,
  projectSectionPath,
  projectSegmentOf,
} from "./projectRoutes";

describe("projectRoutes（项目内路径构造）", () => {
  it("首页路径收在 /-", () => {
    expect(projectHomePath("acme/web")).toBe("/projects/acme/web/-");
  });

  it("分区路径追加段名", () => {
    expect(projectSectionPath("acme/web", "pipelines")).toBe("/projects/acme/web/-/pipelines");
  });

  it("省略段名等同于首页", () => {
    expect(projectSectionPath("acme/web")).toBe(projectHomePath("acme/web"));
    expect(projectSectionPath("acme/web", "")).toBe(projectHomePath("acme/web"));
  });

  it("仓库与流水线路径带实体 id", () => {
    expect(projectGitRepoPath("acme/web", "7")).toBe("/projects/acme/web/-/git-repos/7");
    expect(projectPipelinePath("acme/web", 12)).toBe("/projects/acme/web/-/pipelines/12");
  });

  it("段名与路由名互映，首页段为空", () => {
    expect(projectRouteNameOf("")).toBe("home");
    expect(projectRouteNameOf("pipelines")).toBe("pipelines");
    expect(projectSegmentOf("home")).toBe("");
    expect(projectSegmentOf("pipelines")).toBe("pipelines");
  });

  it("多级 fullPath 的斜杠保持原样，不被百分号编码", () => {
    const path = projectGitRepoPath("acme/group/sub", "7");

    expect(path).toBe("/projects/acme/group/sub/-/git-repos/7");
    expect(path).not.toContain("%2F");
  });
});
