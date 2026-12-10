/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { Page } from "@/shared/contract";

import type {
  GitRepoAdminFilter,
  GitRepoAdminVO,
  GitRepoBasicForm,
  GitRepoBasicVO,
  GitRepoBrief,
  GitRepoCreateForm,
  GitRepoFilter,
  GitRepoLiteVO,
  GitRepoPasswordCredentialInput,
  GitRepoSourceAttrsForm,
  GitRepoSourceAttrsVO,
  GitRepoSshKeyCredentialInput,
  GitRepoUrlsForm,
  GitRepoUrlsVO,
  IssuedCredentialVO,
  PasswordCredentialVO,
  SshKeyCredentialVO,
} from "@/api/schema";

import { defineApi, DELETE, GET, LIST, numericId, POST, PUT, SEARCH, typeOf } from "@/shared/http/dsl";

/** UI form types keep the raw id coming from selects / route params. */
type IdInput = string | number;

export type GitRepoFilterUi = Omit<GitRepoFilter, "projectId" | "instanceId"> & {
  projectId?: IdInput;
  instanceId?: IdInput;
};

export type GitRepoCreateUiForm = Omit<GitRepoCreateForm, "instanceId"> & { instanceId: IdInput };

function gitRepoFilterWire(f: GitRepoFilterUi): GitRepoFilter {
  const { projectId, instanceId, ...rest } = f;
  return {
    ...rest,
    ...(projectId !== undefined ? { projectId: numericId(projectId) } : {}),
    ...(instanceId !== undefined ? { instanceId: numericId(instanceId) } : {}),
  };
}

export function gitRepoCreateWire(f: GitRepoCreateUiForm): GitRepoCreateForm {
  return { ...f, instanceId: numericId(f.instanceId) };
}

export const GitReposApi = defineApi({
  find: GET({
    url: "/git-repos/{repoId}",
    returns: typeOf<GitRepoBrief>(),
    path: typeOf<{ repoId: string }>(),
  }),
  updateBasic: PUT({
    url: "/git-repos/{repoId}/basic",
    returns: typeOf<GitRepoBasicVO>(),
    path: typeOf<{ repoId: string }>(),
    body: typeOf<GitRepoBasicForm>(),
  }),
  updateSourceAttrs: PUT({
    url: "/git-repos/{repoId}/source-attrs",
    returns: typeOf<GitRepoSourceAttrsVO>(),
    path: typeOf<{ repoId: string }>(),
    body: typeOf<GitRepoSourceAttrsForm>(),
  }),
  updateUrls: PUT({
    url: "/git-repos/{repoId}/urls",
    returns: typeOf<GitRepoUrlsVO>(),
    path: typeOf<{ repoId: string }>(),
    body: typeOf<GitRepoUrlsForm>(),
  }),
  setSshCredential: PUT({
    url: "/git-repos/{repoId}/credentials/ssh",
    returns: typeOf<SshKeyCredentialVO>(),
    path: typeOf<{ repoId: string }>(),
    body: typeOf<GitRepoSshKeyCredentialInput>(),
  }),
  clearSshCredential: DELETE({
    url: "/git-repos/{repoId}/credentials/ssh",
    returns: typeOf<void>(),
    path: typeOf<{ repoId: string }>(),
  }),
  setPasswordCredential: PUT({
    url: "/git-repos/{repoId}/credentials/password",
    returns: typeOf<PasswordCredentialVO>(),
    path: typeOf<{ repoId: string }>(),
    body: typeOf<GitRepoPasswordCredentialInput>(),
  }),
  clearPasswordCredential: DELETE({
    url: "/git-repos/{repoId}/credentials/password",
    returns: typeOf<void>(),
    path: typeOf<{ repoId: string }>(),
  }),
  revokeCredentials: POST({
    url: "/git-repos/{repoId}/issued-credentials/revoke",
    returns: typeOf<void>(),
    path: typeOf<{ repoId: string }>(),
  }),
  listActiveCredentials: GET({
    url: "/git-repos/{repoId}/issued-credentials/active",
    returns: typeOf<IssuedCredentialVO[]>(),
    path: typeOf<{ repoId: string }>(),
  }),
  archive: POST({
    url: "/git-repos/{repoId}/archive",
    returns: typeOf<void>(),
    path: typeOf<{ repoId: string }>(),
  }),
  unarchive: POST({
    url: "/git-repos/{repoId}/unarchive",
    returns: typeOf<void>(),
    path: typeOf<{ repoId: string }>(),
  }),
  unlink: DELETE({
    url: "/git-repos/{repoId}",
    returns: typeOf<void>(),
    path: typeOf<{ repoId: string }>(),
  }),
});

export const ProjectGitReposApi = defineApi({
  list: LIST({
    url: "/projects/{projectId}/git-repos/list",
    returns: typeOf<GitRepoLiteVO[]>(),
    path: typeOf<{ projectId: number }>(),
    body: gitRepoFilterWire,
  }),
  search: SEARCH({
    url: "/projects/{projectId}/git-repos/search",
    returns: typeOf<Page<GitRepoBrief>>(),
    path: typeOf<{ projectId: number }>(),
    body: typeOf<GitRepoFilter>(),
  }),
});

export const AdminGitReposApi = defineApi({
  search: SEARCH({
    url: "/admin/git-repos/search",
    returns: typeOf<Page<GitRepoAdminVO>>(),
    body: typeOf<GitRepoAdminFilter>(),
  }),
});
