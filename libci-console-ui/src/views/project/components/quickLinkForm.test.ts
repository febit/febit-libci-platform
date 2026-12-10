/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { describe, expect, it } from "vitest";

import type { GitInstanceVO, GitLabProject } from "@/api/schema";
import { fillCloneUrlsFromInstance, gitRepoFormFromGitLab, isLinkableGitLabRepo } from "./quickLinkForm";

describe("fillCloneUrlsFromInstance", () => {
  const instance: GitInstanceVO = {
    baseUrls: {
      repoSsh: "ssh://git@gitea:2222",
      repoHttp: "http://gitea:3000/",
      repoHttps: "https://gitea.example.com",
    },
  };

  it("fills only empty urls and keeps user input", () => {
    const form = { urlHttp: "http://custom/repo.git" };

    fillCloneUrlsFromInstance(form, instance, "/demo/libci-platform/");

    expect(form).toEqual({
      urlSsh: "ssh://git@gitea:2222/demo/libci-platform.git",
      urlHttp: "http://custom/repo.git",
      urlHttps: "https://gitea.example.com/demo/libci-platform.git",
    });
  });

  it("does nothing without a path", () => {
    const form = {};

    fillCloneUrlsFromInstance(form, instance, "  ");

    expect(form).toEqual({});
  });

  it("skips instance fields that are not configured", () => {
    const form = {};

    fillCloneUrlsFromInstance(form, { baseUrls: { repoHttp: "http://gitea:3000" } }, "owner/repo");

    expect(form).toEqual({ urlHttp: "http://gitea:3000/owner/repo.git" });
  });
});

describe("gitLab quick link mapping", () => {
  const repo = {
    id: 8,
    name: "demo",
    pathWithNamespace: "group/demo",
    description: "gitlab repo",
    webUrl: "https://gitlab.example/group/demo",
    httpUrlToRepo: "https://gitlab.example/group/demo.git",
    sshUrlToRepo: "git@gitlab.example:group/demo.git",
    namespace: { id: 5, fullPath: "group" },
    permissions: { projectAccess: { accessLevel: 40 } },
  } satisfies GitLabProject;

  it("only allows Maintainer and above", () => {
    expect(isLinkableGitLabRepo(repo)).toBe(true);
    expect(isLinkableGitLabRepo({ ...repo, permissions: { projectAccess: { accessLevel: 30 } } })).toBe(false);
    expect(isLinkableGitLabRepo({ ...repo, permissions: { groupAccess: { accessLevel: 40 } } })).toBe(true);
  });

  it("maps full path and source attrs for unbind reclaim", () => {
    const form = gitRepoFormFromGitLab(repo, "42");

    expect(form.instanceId).toBe("42");
    expect(form.path).toBe("group/demo");
    expect(form.urlSsh).toBe("git@gitlab.example:group/demo.git");
    expect(form.urlHttps).toBe("https://gitlab.example/group/demo.git");
    expect(form.sourceAttrs).toMatchObject({
      repoId: 8,
      namespaceId: 5,
      namespacePath: "group",
      orgPath: "group",
      homeUrl: "https://gitlab.example/group/demo",
    });
  });
});
