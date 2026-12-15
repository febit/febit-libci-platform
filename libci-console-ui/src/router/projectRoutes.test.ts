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

describe("projectRoutes (in-project path building)", () => {
  it("home path resolves to /-", () => {
    expect(projectHomePath("acme/web")).toBe("/projects/acme/web/-");
  });

  it("section path appends segment name", () => {
    expect(projectSectionPath("acme/web", "pipelines")).toBe("/projects/acme/web/-/pipelines");
  });

  it("omitted segment means home", () => {
    expect(projectSectionPath("acme/web")).toBe(projectHomePath("acme/web"));
    expect(projectSectionPath("acme/web", "")).toBe(projectHomePath("acme/web"));
  });

  it("repo and pipeline paths carry entity id", () => {
    expect(projectGitRepoPath("acme/web", "7")).toBe("/projects/acme/web/-/git-repos/7");
    expect(projectPipelinePath("acme/web", 12)).toBe("/projects/acme/web/-/pipelines/12");
  });

  it("segment names map to route names, home segment empty", () => {
    expect(projectRouteNameOf("")).toBe("home");
    expect(projectRouteNameOf("pipelines")).toBe("pipelines");
    expect(projectSegmentOf("home")).toBe("");
    expect(projectSegmentOf("pipelines")).toBe("pipelines");
  });

  it("slashes in nested fullPath kept as-is, not percent-encoded", () => {
    const path = projectGitRepoPath("acme/group/sub", "7");

    expect(path).toBe("/projects/acme/group/sub/-/git-repos/7");
    expect(path).not.toContain("%2F");
  });
});
