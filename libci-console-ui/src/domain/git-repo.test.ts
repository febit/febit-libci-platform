/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { GitRepoCardData } from "@/api/schema";
import { describe, expect, it } from "vitest";

import { quickLinkKindOfRepo, splitRepoPath } from "./git-repo";

const repoBase = {
  id: 9,
  projectId: 1,
  name: "demo",
  path: "acme/demo",
  instanceId: 7,
  orgPath: "acme",
};

function repoWithKind(kind: string, overrides: Partial<GitRepoCardData> = {}): GitRepoCardData {
  return { ...repoBase, instance: { id: 7, kind }, ...overrides } as GitRepoCardData;
}

describe("splitRepoPath", () => {
  it("splits the full owner/repo path", () => {
    expect(splitRepoPath("demo/libci-platform")).toEqual({ owner: "demo", name: "libci-platform" });
  });

  it("treats only the last segment as the name, keeping a nested namespace as the owner", () => {
    expect(splitRepoPath("group/sub/repo")).toEqual({ owner: "group/sub", name: "repo" });
  });

  it("returns an empty owner for a bare name and for blank input", () => {
    expect(splitRepoPath("libci")).toEqual({ owner: "", name: "libci" });
    expect(splitRepoPath(null)).toEqual({ owner: "", name: "" });
  });
});

describe("quickLinkKindOfRepo", () => {
  it("resolves Gitea and GitLab repositories", () => {
    expect(quickLinkKindOfRepo(repoWithKind("GITEA_CE"))).toBe("gitea");
    expect(quickLinkKindOfRepo(repoWithKind("GITLAB_PREMIUM"))).toBe("gitlab");
  });

  it("skips repositories without the platform context required for cleanup", () => {
    expect(quickLinkKindOfRepo(repoWithKind("GITHUB"))).toBeNull();
    expect(quickLinkKindOfRepo(repoWithKind("GITEA_CE", { orgPath: undefined }))).toBeNull();
    expect(quickLinkKindOfRepo(repoWithKind("GITLAB_CE", { path: undefined }))).toBeNull();
    expect(quickLinkKindOfRepo(repoWithKind("GITLAB_CE", { instanceId: undefined }))).toBeNull();
  });
});
