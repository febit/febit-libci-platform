/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { GitInstanceKind, GitRepoCardData } from "@/api/schema";
import { beforeEach, describe, expect, it, vi } from "vitest";
import {
  GIT_REPO_QUICKLINK_REAUTH_REQUIRED,
  hasUsableDelegateToken,
  useGitRepoQuickLinkCleanup,
} from "./useGitRepoQuickLinkCleanup";

const mocks = vi.hoisted(() => ({
  remove: vi.fn(async () => {}),
  revoke: vi.fn(async () => {}),
  giteaToken: null as { accessToken: string } | null,
  gitLabToken: null as { accessToken: string } | null,
}));

vi.mock("@/api", () => ({
  GITEA_DELEGATE_TOKEN_HEADER: "X-Gitea-Token",
  GITLAB_DELEGATE_TOKEN_HEADER: "X-GitLab-Token",
  GiteaBotsApi: { remove: mocks.remove },
  GitLabBotsApi: { revoke: mocks.revoke },
}));

vi.mock("@/stores/project", () => ({
  useProjectStore: () => ({ projectId: 1 }),
}));

vi.mock("@/shared/oauth/gitea", () => ({
  loadDelegateToken: () => mocks.giteaToken,
  isDelegateTokenUsable: (token: { accessToken: string } | null) => token !== null,
  REQUIRED_DELEGATE_SCOPE: "write:repository",
}));

vi.mock("@/shared/oauth/gitlab", () => ({
  loadDelegateToken: () => mocks.gitLabToken,
  isDelegateTokenUsable: (token: { accessToken: string } | null) => token !== null,
  REQUIRED_DELEGATE_SCOPE: "api",
}));

vi.mock("vue-i18n", async importOriginal => ({
  ...(await importOriginal<typeof import("vue-i18n")>()),
  useI18n: () => ({ t: (key: string) => key }),
}));

vi.mock("@/shared/composables/useFeedback", async importOriginal => ({
  ...(await importOriginal<typeof import("@/shared/composables/useFeedback")>()),
  useFeedback: () => ({ message: vi.fn(), notify: vi.fn(), modal: vi.fn() }),
}));

function repo(kind: GitInstanceKind | "GITHUB"): GitRepoCardData {
  return {
    id: 9,
    projectId: 1,
    name: "demo",
    path: "acme/demo",
    instanceId: 7,
    orgPath: "acme",
    instance: { id: 7, kind: kind as GitInstanceKind },
  };
}

describe("composables/useGitRepoQuickLinkCleanup", () => {
  beforeEach(() => {
    vi.clearAllMocks();
    mocks.giteaToken = { accessToken: "gitea-token" };
    mocks.gitLabToken = { accessToken: "gitlab-token" };
  });

  it("removes the Gitea collaborator for Gitea repos", async () => {
    const { needsCleanup, cleanupForUnbind } = useGitRepoQuickLinkCleanup();
    const row = repo("GITEA_CE");

    expect(needsCleanup(row)).toBe(true);
    await cleanupForUnbind(row);

    expect(mocks.remove).toHaveBeenCalledWith({
      projectId: 1,
      gitInstanceId: 7,
      owner: "acme",
      repo: "demo",
      headers: { "X-Gitea-Token": "gitea-token" },
    });
    expect(mocks.revoke).not.toHaveBeenCalled();
  });

  it("revokes the GitLab project access token for GitLab repos", async () => {
    const { needsCleanup, cleanupForUnbind } = useGitRepoQuickLinkCleanup();
    const row = repo("GITLAB_CE");

    expect(needsCleanup(row)).toBe(true);
    await cleanupForUnbind(row);

    expect(mocks.revoke).toHaveBeenCalledWith({
      projectId: 1,
      gitInstanceId: 7,
      projectPath: "acme/demo",
      headers: { "X-GitLab-Token": "gitlab-token" },
    });
    expect(mocks.remove).not.toHaveBeenCalled();
  });

  it("skips cleanup for unsupported providers", async () => {
    const { needsCleanup, cleanupForUnbind } = useGitRepoQuickLinkCleanup();
    const row = repo("GITHUB");

    expect(needsCleanup(row)).toBe(false);
    await cleanupForUnbind(row);

    expect(mocks.remove).not.toHaveBeenCalled();
    expect(mocks.revoke).not.toHaveBeenCalled();
  });

  it("reports delegate token usability without running cleanup", () => {
    expect(hasUsableDelegateToken(repo("GITLAB_CE"))).toBe(true);
    expect(hasUsableDelegateToken(repo("GITHUB"))).toBe(true);

    mocks.gitLabToken = null;
    expect(hasUsableDelegateToken(repo("GITLAB_CE"))).toBe(false);
  });

  it("asks for reauthorization when the required delegate token is missing", async () => {
    mocks.gitLabToken = null;
    const { needsCleanup, cleanupForUnbind } = useGitRepoQuickLinkCleanup();
    const row = repo("GITLAB_PREMIUM");

    expect(needsCleanup(row)).toBe(true);
    await expect(cleanupForUnbind(row)).rejects.toMatchObject({
      code: GIT_REPO_QUICKLINK_REAUTH_REQUIRED,
    });
    expect(mocks.revoke).not.toHaveBeenCalled();
  });
});
