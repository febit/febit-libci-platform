/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type {
  AccountAdminFilter,
  AccountBriefForm,
  AccountCreateForm,
  AccountFilter,
  AccountIdListQuery,
  AccountPublicVO,
  AccountUpdateForm,
  AccountVO,
  BotTokenVO,
  PasswordResetForm,
} from "@/api/schema";
import type { Page } from "@/shared/contract";

import { defineApi, DELETE, GET, POST, PUT, SEARCH, typeOf } from "@/shared/http/dsl";

export const AccountsApi = defineApi({
  briefs: POST({
    url: "/accounts/briefs",
    returns: typeOf<AccountPublicVO[]>(),
    body: typeOf<AccountBriefForm>(),
  }),
  search: SEARCH({
    url: "/accounts/search",
    returns: typeOf<Page<AccountPublicVO>>(),
    body: typeOf<AccountFilter>(),
  }),
});

export const AdminAccountsApi = defineApi({
  search: SEARCH({
    url: "/admin/accounts/search",
    returns: typeOf<Page<AccountVO>>(),
    body: typeOf<AccountAdminFilter>(),
  }),
  create: POST({
    url: "/admin/accounts",
    returns: typeOf<AccountVO>(),
    body: typeOf<AccountCreateForm>(),
  }),
  update: PUT({
    url: "/admin/accounts/{id}",
    returns: typeOf<AccountVO>(),
    path: typeOf<{ id: number }>(),
    body: typeOf<AccountUpdateForm>(),
  }),
  find: GET({
    url: "/admin/accounts/{id}",
    returns: typeOf<AccountVO>(),
    path: typeOf<{ id: number }>(),
  }),
  remove: DELETE({
    url: "/admin/accounts/{id}",
    returns: typeOf<void>(),
    path: typeOf<{ id: number }>(),
  }),
  batchRemove: DELETE({
    url: "/admin/accounts",
    returns: typeOf<void>(),
    query: typeOf<AccountIdListQuery>(),
  }),
  resetPassword: POST({
    url: "/admin/accounts/{id}/password/reset",
    returns: typeOf<void>(),
    path: typeOf<{ id: number }>(),
    body: typeOf<PasswordResetForm>(),
  }),
  resetMfa: POST({
    url: "/admin/accounts/{id}/mfa/reset",
    returns: typeOf<void>(),
    path: typeOf<{ id: number }>(),
  }),
  enable: POST({
    url: "/admin/accounts/{id}/enable",
    returns: typeOf<void>(),
    path: typeOf<{ id: number }>(),
  }),
  block: POST({
    url: "/admin/accounts/{id}/block",
    returns: typeOf<void>(),
    path: typeOf<{ id: number }>(),
  }),
  deactivate: POST({
    url: "/admin/accounts/{id}/deactivate",
    returns: typeOf<void>(),
    path: typeOf<{ id: number }>(),
  }),
});

export const AdminBotsApi = defineApi({
  issueToken: POST({
    url: "/admin/bots/{id}/token",
    returns: typeOf<BotTokenVO>(),
    path: typeOf<{ id: number }>(),
  }),
});
