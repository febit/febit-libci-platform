/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type {
  GitInstanceAdminFilter,
  GitInstanceAdminInput,
  GitInstanceAdminVO,
  GitInstanceCreateForm,
  GitInstanceFilter,
  GitInstanceLiteVO,
  GitInstanceOauthInput,
  GitInstanceQuickLinkConfigInput,
  GitInstanceUpdateForm,
  GitInstanceVO,
} from "@/api/schema";
import type { Page } from "@/shared/contract";

import { defineApi, DELETE, GET, LIST, numericId, POST, PUT, SEARCH, typeOf } from "@/shared/http/dsl";

const idTransform = { id: numericId };

export const GitInstancesApi = defineApi({
  list: LIST({
    url: "/git-instances/list",
    returns: typeOf<GitInstanceLiteVO[]>(),
    body: typeOf<GitInstanceFilter>(),
  }),
  find: GET({
    url: "/git-instances/{id}",
    returns: typeOf<GitInstanceVO>(),
    path: typeOf<{ id: string }>(),
    transform: idTransform,
  }),
});

export const AdminGitInstancesApi = defineApi({
  search: SEARCH({
    url: "/admin/git-instances/search",
    returns: typeOf<Page<GitInstanceAdminVO>>(),
    body: typeOf<GitInstanceAdminFilter>(),
  }),
  create: POST({
    url: "/admin/git-instances",
    returns: typeOf<GitInstanceAdminVO>(),
    body: typeOf<GitInstanceCreateForm>(),
  }),
  find: GET({
    url: "/admin/git-instances/{id}",
    returns: typeOf<GitInstanceAdminVO>(),
    path: typeOf<{ id: string }>(),
    transform: idTransform,
  }),
  update: PUT({
    url: "/admin/git-instances/{id}",
    returns: typeOf<GitInstanceAdminVO>(),
    path: typeOf<{ id: string }>(),
    transform: idTransform,
    body: typeOf<GitInstanceUpdateForm>(),
  }),
  setAdminCredential: PUT({
    url: "/admin/git-instances/{id}/admin-credential",
    returns: typeOf<GitInstanceAdminVO>(),
    path: typeOf<{ id: string }>(),
    transform: idTransform,
    body: typeOf<GitInstanceAdminInput>(),
  }),
  clearAdminCredential: DELETE({
    url: "/admin/git-instances/{id}/admin-credential",
    returns: typeOf<void>(),
    path: typeOf<{ id: string }>(),
    transform: idTransform,
  }),
  setOauthCredential: PUT({
    url: "/admin/git-instances/{id}/oauth-credential",
    returns: typeOf<GitInstanceAdminVO>(),
    path: typeOf<{ id: string }>(),
    transform: idTransform,
    body: typeOf<GitInstanceOauthInput>(),
  }),
  clearOauthCredential: DELETE({
    url: "/admin/git-instances/{id}/oauth-credential",
    returns: typeOf<void>(),
    path: typeOf<{ id: string }>(),
    transform: idTransform,
  }),
  setQuickLinkConfig: PUT({
    url: "/admin/git-instances/{id}/quick-link-config",
    returns: typeOf<GitInstanceAdminVO>(),
    path: typeOf<{ id: string }>(),
    transform: idTransform,
    body: typeOf<GitInstanceQuickLinkConfigInput>(),
  }),
  enableQuickLink: POST({
    url: "/admin/git-instances/{id}/quick-link/enable",
    returns: typeOf<void>(),
    path: typeOf<{ id: string }>(),
    transform: idTransform,
  }),
  disableQuickLink: POST({
    url: "/admin/git-instances/{id}/quick-link/disable",
    returns: typeOf<void>(),
    path: typeOf<{ id: string }>(),
    transform: idTransform,
  }),
  enable: POST({
    url: "/admin/git-instances/{id}/enable",
    returns: typeOf<void>(),
    path: typeOf<{ id: string }>(),
    transform: idTransform,
  }),
  disable: POST({
    url: "/admin/git-instances/{id}/disable",
    returns: typeOf<void>(),
    path: typeOf<{ id: string }>(),
    transform: idTransform,
  }),
});
