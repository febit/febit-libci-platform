/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { gitRepoCreateWire } from "./git-repo";
import type {
  GiteaBotInstanceForm,
  GiteaBotRepoForm,
  GiteaBotVO,
  GiteaOAuthAuthorizeVO,
  GiteaOAuthTokenExchangeForm,
  GiteaOAuthTokenVO,
  GiteaRepoSearchForm,
  GiteaRepository,
  GiteaWebhook,
  GiteaWebhookTargetForm,
  GitRepoBrief,
} from "@/api/schema";
import type { Page } from "@/shared/contract";
import { defineApi, DELETE, GET, LIST, numericId, POST, SEARCH, typeOf } from "@/shared/http/dsl";

export const GITEA_DELEGATE_TOKEN_HEADER = "X-LibCI-Gitea-Token";

/** UI-side ids stay as the raw string/number coming from selects and route params. */
type IdInput = string | number;

export type GiteaBotRepoUiForm = Omit<GiteaBotRepoForm, "gitInstanceId"> & { gitInstanceId: IdInput };
export interface GiteaBotInstanceUiForm {
  gitInstanceId: IdInput;
}
export type GiteaWebhookTargetUiForm = Omit<GiteaWebhookTargetForm, "gitInstanceId"> & {
  gitInstanceId: IdInput;
};

function botRepoWire(f: GiteaBotRepoUiForm): GiteaBotRepoForm {
  return { ...f, gitInstanceId: numericId(f.gitInstanceId) };
}

function botInstanceWire(f: GiteaBotInstanceUiForm): GiteaBotInstanceForm {
  return { gitInstanceId: numericId(f.gitInstanceId) };
}

function webhookTargetWire(f: GiteaWebhookTargetUiForm): GiteaWebhookTargetForm {
  return { ...f, gitInstanceId: numericId(f.gitInstanceId) };
}

const gitInstanceTransform = { gitInstanceId: numericId };

export const GiteaOAuthApi = defineApi({
  authorize: GET({
    url: "/gitea/instances/{gitInstanceId}/oauth/authorize",
    returns: typeOf<GiteaOAuthAuthorizeVO>(),
    path: typeOf<{ gitInstanceId: string }>(),
    transform: gitInstanceTransform,
  }),
  exchange: POST({
    url: "/gitea/instances/{gitInstanceId}/oauth/token",
    returns: typeOf<GiteaOAuthTokenVO>(),
    path: typeOf<{ gitInstanceId: string }>(),
    body: typeOf<GiteaOAuthTokenExchangeForm>(),
    transform: gitInstanceTransform,
  }),
});

export const GiteaReposApi = defineApi({
  search: SEARCH({
    url: "/gitea/instances/{gitInstanceId}/repos/search",
    returns: typeOf<Page<GiteaRepository>>(),
    path: typeOf<{ gitInstanceId: string }>(),
    body: typeOf<GiteaRepoSearchForm>(),
    transform: gitInstanceTransform,
  }),
  link: POST({
    url: "/projects/{projectId}/gitea/git-repos/link",
    returns: typeOf<GitRepoBrief>(),
    path: typeOf<{ projectId: number }>(),
    body: gitRepoCreateWire,
  }),
});

export const GiteaBotsApi = defineApi({
  issue: POST({
    url: "/projects/{projectId}/gitea/bots/token/issue",
    returns: typeOf<GiteaBotVO>(),
    path: typeOf<{ projectId: number }>(),
    body: botInstanceWire,
  }),
  add: POST({
    url: "/projects/{projectId}/gitea/bots/collaborator",
    returns: typeOf<void>(),
    path: typeOf<{ projectId: number }>(),
    body: botRepoWire,
  }),
  remove: DELETE({
    url: "/projects/{projectId}/gitea/bots/collaborator",
    returns: typeOf<void>(),
    path: typeOf<{ projectId: number }>(),
    query: typeOf<GiteaBotRepoForm>(),
  }),
  revoke: DELETE({
    url: "/projects/{projectId}/gitea/bots/token",
    returns: typeOf<void>(),
    path: typeOf<{ projectId: number }>(),
    query: typeOf<GiteaBotInstanceForm>(),
  }),
});

export const GiteaWebhooksApi = defineApi({
  reconcile: POST({
    url: "/projects/{projectId}/gitea/webhooks/reconcile",
    returns: typeOf<void>(),
    path: typeOf<{ projectId: number }>(),
    body: webhookTargetWire,
  }),
  inspect: LIST({
    url: "/projects/{projectId}/gitea/webhooks/inspect",
    returns: typeOf<GiteaWebhook[]>(),
    path: typeOf<{ projectId: number }>(),
    body: webhookTargetWire,
  }),
});
