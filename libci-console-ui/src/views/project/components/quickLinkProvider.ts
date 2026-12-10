/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type {
  GiteaBotRepoUiForm,
  GiteaWebhookTargetUiForm,
  GitLabBotRepoUiForm,
  GitLabWebhookTargetUiForm,
  GitRepoCreateUiForm,
} from "@/api";
import {
  GITEA_DELEGATE_TOKEN_HEADER,
  GiteaBotsApi,
  GiteaReposApi,
  GiteaWebhooksApi,
  GITLAB_DELEGATE_TOKEN_HEADER,
  GitLabBotsApi,
  GitLabReposApi,
  GitLabWebhooksApi,
} from "@/api";
import type { GiteaRepository, GitLabProject, GitRepoBrief } from "@/api/schema";
import type { Page, Pageable, Source } from "@/shared/contract";
import type { QuickLinkKind } from "@/domain/git-repo";
import type { GitRepoForm } from "./quickLinkForm";
import {
  gitRepoFormFromGitea,
  gitRepoFormFromGitLab,
  gitRepoOwnerOf,
  isLinkableGiteaRepo,
  isLinkableGitLabRepo,
} from "./quickLinkForm";

export interface QuickLinkRepoView {
  key: string;
  displayName: string;
  description: string;
  isPrivate: boolean;
  canLink: boolean;
  raw: GiteaRepository | GitLabProject;
}

export interface QuickLinkBotCredential {
  username: string;
  token: string;
  issuedAt?: string | null;
  expiresAt?: string | null;
}

interface QuickLinkSearchArgs {
  gitInstanceId: string;
  q: string;
  page?: Pageable;
  token: string;
}

interface QuickLinkRepoArgs {
  projectId: number;
  instanceId: string;
  repo: QuickLinkRepoView;
  token: string;
}

export interface QuickLinkProvider {
  kind: QuickLinkKind;
  search: (args: QuickLinkSearchArgs) => Source<Page<QuickLinkRepoView>>;
  link: (args: { projectId: number; body: GitRepoCreateUiForm; token: string }) => Promise<GitRepoBrief>;
  issue: (args: QuickLinkRepoArgs) => Promise<QuickLinkBotCredential>;
  grantAccess: (args: QuickLinkRepoArgs) => Promise<void>;
  reconcileWebhook: (args: QuickLinkRepoArgs) => Promise<void>;
  toForm: (repo: QuickLinkRepoView, instanceId: string) => GitRepoForm;
}

function giteaRepoBody(instanceId: string, repo: QuickLinkRepoView): GiteaBotRepoUiForm {
  const raw = repo.raw as GiteaRepository;
  return {
    gitInstanceId: instanceId,
    owner: gitRepoOwnerOf(raw),
    repo: raw.name ?? "",
  };
}

function gitLabRepoBody(instanceId: string, repo: QuickLinkRepoView): GitLabBotRepoUiForm {
  return {
    gitInstanceId: instanceId,
    projectPath: repo.key,
  };
}

const giteaProvider: QuickLinkProvider = {
  kind: "gitea",
  search({ gitInstanceId, q, page, token }) {
    return GiteaReposApi.search({
      gitInstanceId,
      body: { q: q || null },
      page,
      headers: { [GITEA_DELEGATE_TOKEN_HEADER]: token },
    }).map(data => ({
      rows: data.rows.map((raw): QuickLinkRepoView => ({
        key: raw.fullName ?? "",
        displayName: raw.fullName ?? raw.name ?? "",
        description: raw.description ?? raw.defaultBranch ?? "",
        isPrivate: raw.private === true,
        canLink: isLinkableGiteaRepo(raw),
        raw,
      })),
      meta: data.meta,
    }));
  },
  async link({ projectId, body, token }) {
    return GiteaReposApi.link({
      projectId,
      body,
      headers: { [GITEA_DELEGATE_TOKEN_HEADER]: token },
    });
  },
  // Gitea issues the token with the platform admin credential, not the delegate token.
  async issue({ projectId, instanceId }) {
    return GiteaBotsApi.issue({ projectId, body: { gitInstanceId: instanceId } });
  },
  async grantAccess({ projectId, instanceId, repo, token }) {
    await GiteaBotsApi.add({
      projectId,
      body: giteaRepoBody(instanceId, repo),
      headers: { [GITEA_DELEGATE_TOKEN_HEADER]: token },
    });
  },
  async reconcileWebhook({ projectId, instanceId, repo, token }) {
    const body: GiteaWebhookTargetUiForm = giteaRepoBody(instanceId, repo);
    await GiteaWebhooksApi.reconcile({
      projectId,
      body,
      headers: { [GITEA_DELEGATE_TOKEN_HEADER]: token },
    });
  },
  toForm(repo, instanceId) {
    return gitRepoFormFromGitea(repo.raw as GiteaRepository, instanceId);
  },
};

const gitLabProvider: QuickLinkProvider = {
  kind: "gitlab",
  search({ gitInstanceId, q, page, token }) {
    return GitLabReposApi.search({
      gitInstanceId,
      body: { q: q || null },
      page,
      headers: { [GITLAB_DELEGATE_TOKEN_HEADER]: token },
    }).map(data => ({
      rows: data.rows.map((raw): QuickLinkRepoView => ({
        key: raw.pathWithNamespace ?? "",
        displayName: raw.pathWithNamespace ?? raw.nameWithNamespace ?? raw.name ?? "",
        description: raw.description ?? raw.defaultBranch ?? "",
        isPrivate: raw.visibility === "private",
        canLink: isLinkableGitLabRepo(raw),
        raw,
      })),
      meta: data.meta,
    }));
  },
  async link({ projectId, body, token }) {
    return GitLabReposApi.link({
      projectId,
      body,
      headers: { [GITLAB_DELEGATE_TOKEN_HEADER]: token },
    });
  },
  async issue({ projectId, instanceId, repo, token }) {
    return GitLabBotsApi.issue({
      projectId,
      body: gitLabRepoBody(instanceId, repo),
      headers: { [GITLAB_DELEGATE_TOKEN_HEADER]: token },
    });
  },
  // A project access token already creates its MAINTAINER member; no collaborator call exists on GitLab.
  async grantAccess() {},
  async reconcileWebhook({ projectId, instanceId, repo, token }) {
    const body: GitLabWebhookTargetUiForm = {
      gitInstanceId: instanceId,
      project: repo.key,
    };
    await GitLabWebhooksApi.reconcile({
      projectId,
      body,
      headers: { [GITLAB_DELEGATE_TOKEN_HEADER]: token },
    });
  },
  toForm(repo, instanceId) {
    return gitRepoFormFromGitLab(repo.raw as GitLabProject, instanceId);
  },
};

export function quickLinkProviderOf(kind: QuickLinkKind): QuickLinkProvider {
  return kind === "gitlab" ? gitLabProvider : giteaProvider;
}
