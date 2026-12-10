/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { gitRepoCreateWire } from "./git-repo";
import type {
  GitLabBotRepoForm,
  GitLabBotVO,
  GitLabOAuthAuthorizeVO,
  GitLabOAuthTokenExchangeForm,
  GitLabOAuthTokenVO,
  GitLabProject,
  GitLabRepoSearchForm,
  GitLabWebhook,
  GitLabWebhookTargetForm,
  GitRepoBrief,
} from "@/api/schema";
import type { Page } from "@/shared/contract";
import { defineApi, DELETE, GET, LIST, numericId, POST, SEARCH, typeOf } from "@/shared/http/dsl";

export const GITLAB_DELEGATE_TOKEN_HEADER = "X-LibCI-GitLab-Token";

/** UI-side ids stay as the raw string/number coming from selects and route params. */
type IdInput = string | number;

export type GitLabBotRepoUiForm = Omit<GitLabBotRepoForm, "gitInstanceId"> & { gitInstanceId: IdInput };
export type GitLabWebhookTargetUiForm = Omit<GitLabWebhookTargetForm, "gitInstanceId"> & {
  gitInstanceId: IdInput;
};

function botRepoWire(f: GitLabBotRepoUiForm): GitLabBotRepoForm {
  return { ...f, gitInstanceId: numericId(f.gitInstanceId) };
}

function webhookTargetWire(f: GitLabWebhookTargetUiForm): GitLabWebhookTargetForm {
  return { ...f, gitInstanceId: numericId(f.gitInstanceId) };
}

const gitInstanceTransform = { gitInstanceId: numericId };

export const GitLabOAuthApi = defineApi({
  authorize: GET({
    url: "/gitlab/instances/{gitInstanceId}/oauth/authorize",
    returns: typeOf<GitLabOAuthAuthorizeVO>(),
    path: typeOf<{ gitInstanceId: string }>(),
    query: typeOf<{ codeChallenge: string }>(),
    transform: gitInstanceTransform,
  }),
  exchange: POST({
    url: "/gitlab/instances/{gitInstanceId}/oauth/token",
    returns: typeOf<GitLabOAuthTokenVO>(),
    path: typeOf<{ gitInstanceId: string }>(),
    body: typeOf<GitLabOAuthTokenExchangeForm>(),
    transform: gitInstanceTransform,
  }),
});

export const GitLabReposApi = defineApi({
  search: SEARCH({
    url: "/gitlab/instances/{gitInstanceId}/repos/search",
    returns: typeOf<Page<GitLabProject>>(),
    path: typeOf<{ gitInstanceId: string }>(),
    body: typeOf<GitLabRepoSearchForm>(),
    transform: gitInstanceTransform,
  }),
  link: POST({
    url: "/projects/{projectId}/gitlab/git-repos/link",
    returns: typeOf<GitRepoBrief>(),
    path: typeOf<{ projectId: number }>(),
    body: gitRepoCreateWire,
  }),
});

export const GitLabBotsApi = defineApi({
  issue: POST({
    url: "/projects/{projectId}/gitlab/bots/token/issue",
    returns: typeOf<GitLabBotVO>(),
    path: typeOf<{ projectId: number }>(),
    body: botRepoWire,
  }),
  revoke: DELETE({
    url: "/projects/{projectId}/gitlab/bots/token",
    returns: typeOf<void>(),
    path: typeOf<{ projectId: number }>(),
    query: typeOf<GitLabBotRepoForm>(),
  }),
});

export const GitLabWebhooksApi = defineApi({
  reconcile: POST({
    url: "/projects/{projectId}/gitlab/webhooks/reconcile",
    returns: typeOf<void>(),
    path: typeOf<{ projectId: number }>(),
    body: webhookTargetWire,
  }),
  inspect: LIST({
    url: "/projects/{projectId}/gitlab/webhooks/inspect",
    returns: typeOf<GitLabWebhook[]>(),
    path: typeOf<{ projectId: number }>(),
    body: webhookTargetWire,
  }),
});
