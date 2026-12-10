/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type {
  GitEventLogFilter,
  GitEventLogVO,
  GitWebhook,
  GitWebhookAdminFilter,
  GitWebhookAdminVO,
  GitWebhookConfigVO,
  GitWebhookCreateForm,
  GitWebhookFilter,
  GitWebhookPreviewForm,
  GitWebhookPreviewVO,
  GitWebhookTokenVO,
  GitWebhookUpdateForm,
  KeysetPage,
  PageSizeQuery,
} from "@/api/schema";
import type { Page } from "@/shared/contract";

import { defineApi, DELETE, GET, LIST, POST, PUT, SEARCH, typeOf } from "@/shared/http/dsl";

export const GitWebhooksApi = defineApi({
  preview: POST({
    url: "/git-repos/{repoId}/webhooks/preview",
    returns: typeOf<GitWebhookPreviewVO>(),
    path: typeOf<{ repoId: string }>(),
    body: typeOf<GitWebhookPreviewForm>(),
  }),
  list: LIST({
    url: "/git-repos/{repoId}/webhooks/list",
    returns: typeOf<GitWebhook[]>(),
    path: typeOf<{ repoId: string }>(),
    body: typeOf<GitWebhookFilter>(),
  }),
  create: POST({
    url: "/git-repos/{repoId}/webhooks",
    returns: typeOf<GitWebhook>(),
    path: typeOf<{ repoId: string }>(),
    body: typeOf<GitWebhookCreateForm>(),
  }),
});

export const WebhooksApi = defineApi({
  token: GET({
    url: "/git-webhooks/{webhookId}/token",
    returns: typeOf<GitWebhookTokenVO>(),
    path: typeOf<{ webhookId: number }>(),
  }),
  get: GET({
    url: "/git-webhooks/{webhookId}",
    returns: typeOf<GitWebhook>(),
    path: typeOf<{ webhookId: number }>(),
  }),
  update: PUT({
    url: "/git-webhooks/{webhookId}",
    returns: typeOf<GitWebhookConfigVO>(),
    path: typeOf<{ webhookId: number }>(),
    body: typeOf<GitWebhookUpdateForm>(),
  }),
  enable: POST({
    url: "/git-webhooks/{webhookId}/enable",
    returns: typeOf<void>(),
    path: typeOf<{ webhookId: number }>(),
  }),
  disable: POST({
    url: "/git-webhooks/{webhookId}/disable",
    returns: typeOf<void>(),
    path: typeOf<{ webhookId: number }>(),
  }),
  deleteById: DELETE({
    url: "/git-webhooks/{webhookId}",
    returns: typeOf<void>(),
    path: typeOf<{ webhookId: number }>(),
  }),
  rotateToken: POST({
    url: "/git-webhooks/{webhookId}/token/rotate",
    returns: typeOf<GitWebhookTokenVO>(),
    path: typeOf<{ webhookId: number }>(),
  }),
  events: SEARCH({
    url: "/git-webhooks/{webhookId}/events/search",
    returns: typeOf<KeysetPage<GitEventLogVO>>(),
    path: typeOf<{ webhookId: number }>(),
    query: typeOf<PageSizeQuery>(),
    body: typeOf<GitEventLogFilter>(),
  }),
});

export const AdminWebhooksApi = defineApi({
  search: SEARCH({
    url: "/admin/webhooks/search",
    returns: typeOf<Page<GitWebhookAdminVO>>(),
    body: typeOf<GitWebhookAdminFilter>(),
  }),
});
