/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type {
  GiteaRepository,
  GitInstanceVO,
  GitLabProject,
  GitRepoCreateForm,
  GitRepoPasswordCredentialInput,
  GitRepoSourceAttrsForm,
  GitRepoSshKeyCredentialInput,
} from "@/api/schema";
import { GITLAB_ACCESS_LEVEL } from "@/api/schema";
import type { CredentialDraftSlice, CredMode } from "./gitRepoCredentialForm";
import { emptyPasswordCredential, emptySshKeyCredential } from "./gitRepoCredentialForm";

export type GitRepoForm = Omit<
  GitRepoCreateForm,
  "instanceId" | "sourceAttrs" | "sshKeyCredential" | "passwordCredential"
> & {
  instanceId: string;
  sourceAttrs: GitRepoSourceAttrsForm;
  sshKeyCredential: GitRepoSshKeyCredentialInput;
  passwordCredential: GitRepoPasswordCredentialInput;
  sshMode?: CredMode;
  passwordMode?: CredMode;
};

export interface GitRepoCloneCredSlice extends CredentialDraftSlice {
  urlSsh?: string | null;
  urlHttp?: string | null;
  urlHttps?: string | null;
}

export type GitRepoBaseSlice = Omit<GitRepoForm, keyof GitRepoCloneCredSlice>;

export function emptyGitRepoForm(): GitRepoForm {
  return {
    instanceId: "",
    name: undefined,
    path: "",
    urlSsh: undefined,
    urlHttp: undefined,
    urlHttps: undefined,
    cmdbUid: undefined,
    description: undefined,
    sshKeyCredential: emptySshKeyCredential(),
    passwordCredential: emptyPasswordCredential(),
    sshMode: undefined,
    passwordMode: undefined,
    sourceAttrs: {
      repoId: undefined,
      namespaceId: undefined,
      namespacePath: undefined,
      rootNamespaceId: undefined,
      rootNamespacePath: undefined,
      orgId: undefined,
      orgPath: undefined,
      homeUrl: undefined,
    },
  };
}

export function fillCloneUrlsFromInstance(
  form: Pick<GitRepoCloneCredSlice, "urlSsh" | "urlHttp" | "urlHttps">,
  instance: GitInstanceVO,
  path: string,
): void {
  const repoPath = path.trim().replace(/^\/+|\/+$/g, "");
  if (!repoPath) {
    return;
  }
  const derive = (base: string | null | undefined): string | undefined => {
    if (!base?.trim()) {
      return undefined;
    }
    const trimmed = base.trim().replace(/\/+$/g, "");
    return `${trimmed}/${repoPath}.git`;
  };
  if (!form.urlSsh?.trim()) {
    form.urlSsh = derive(instance.baseUrls?.repoSsh);
  }
  if (!form.urlHttp?.trim()) {
    form.urlHttp = derive(instance.baseUrls?.repoHttp);
  }
  if (!form.urlHttps?.trim()) {
    form.urlHttps = derive(instance.baseUrls?.repoHttps);
  }
}

export function gitRepoOwnerOf(repo: GiteaRepository): string {
  return repo.fullName?.split("/")[0] ?? repo.owner?.login ?? "";
}

export function isLinkableGiteaRepo(repo: GiteaRepository): boolean {
  return !!repo.permissions?.admin;
}

export function gitRepoFormFromGitea(repo: GiteaRepository, instanceId: string): GitRepoForm {
  const cloneUrl = repo.cloneUrl ?? "";
  // orgPath must be kept: it locates the Gitea repo when reclaiming on unbind.
  const owner = gitRepoOwnerOf(repo);
  const ownerId = repo.owner?.id ?? undefined;
  return {
    instanceId,
    name: repo.name ?? undefined,
    // `path` is the full "owner/repo": it is the per-instance unique key, and the Gitea reader splits it.
    path: repo.fullName ?? "",
    urlSsh: repo.sshUrl ?? undefined,
    urlHttp: cloneUrl.startsWith("http://") ? cloneUrl : undefined,
    urlHttps: cloneUrl.startsWith("https://") ? cloneUrl : undefined,
    cmdbUid: undefined,
    description: repo.description ?? undefined,
    sshKeyCredential: emptySshKeyCredential(),
    passwordCredential: emptyPasswordCredential(),
    sshMode: undefined,
    passwordMode: undefined,
    sourceAttrs: {
      repoId: repo.id ?? undefined,
      namespaceId: ownerId,
      namespacePath: owner || undefined,
      rootNamespaceId: ownerId,
      rootNamespacePath: owner || undefined,
      orgId: ownerId,
      orgPath: owner || undefined,
      homeUrl: repo.htmlUrl ?? undefined,
    },
  };
}

export function isLinkableGitLabRepo(repo: GitLabProject): boolean {
  const level = Math.max(
    repo.permissions?.projectAccess?.accessLevel ?? GITLAB_ACCESS_LEVEL.NO_ACCESS,
    repo.permissions?.groupAccess?.accessLevel ?? GITLAB_ACCESS_LEVEL.NO_ACCESS,
  );
  return level >= GITLAB_ACCESS_LEVEL.MAINTAINER;
}

export function gitLabRepoPath(repo: GitLabProject): string {
  return repo.pathWithNamespace ?? "";
}

export function gitRepoFormFromGitLab(repo: GitLabProject, instanceId: string): GitRepoForm {
  const cloneUrl = repo.httpUrlToRepo ?? "";
  const namespaceId = repo.namespace?.id ?? undefined;
  const namespacePath = repo.namespace?.fullPath ?? undefined;
  return {
    instanceId,
    name: repo.name ?? undefined,
    path: gitLabRepoPath(repo),
    urlSsh: repo.sshUrlToRepo ?? undefined,
    urlHttp: cloneUrl.startsWith("http://") ? cloneUrl : undefined,
    urlHttps: cloneUrl.startsWith("https://") ? cloneUrl : undefined,
    cmdbUid: undefined,
    description: repo.description ?? undefined,
    sshKeyCredential: emptySshKeyCredential(),
    passwordCredential: emptyPasswordCredential(),
    sshMode: undefined,
    passwordMode: undefined,
    sourceAttrs: {
      repoId: repo.id ?? undefined,
      namespaceId,
      namespacePath,
      rootNamespaceId: namespaceId,
      rootNamespacePath: namespacePath,
      orgId: namespaceId,
      orgPath: namespacePath,
      homeUrl: repo.webUrl ?? undefined,
    },
  };
}
