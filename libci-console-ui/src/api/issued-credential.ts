/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type {
  IssuedCredentialAdminVO,
  IssuedCredentialExpiringQuery,
  IssuedCredentialFilter,
  IssuedCredentialScopeQuery,
  IssuedCredentialTokenForm,
} from "@/api/schema";
import type { Page } from "@/shared/contract";

import { defineApi, GET, POST, SEARCH, typeOf } from "@/shared/http/dsl";

export const AdminIssuedCredentialsApi = defineApi({
  search: SEARCH({
    url: "/admin/issued-credentials/search",
    returns: typeOf<Page<IssuedCredentialAdminVO>>(),
    body: typeOf<IssuedCredentialFilter>(),
  }),
  byScope: GET({
    url: "/admin/issued-credentials/by-scope",
    returns: typeOf<IssuedCredentialAdminVO[]>(),
    query: typeOf<IssuedCredentialScopeQuery>(),
  }),
  expiring: GET({
    url: "/admin/issued-credentials/expiring",
    returns: typeOf<IssuedCredentialAdminVO[]>(),
    query: typeOf<IssuedCredentialExpiringQuery>(),
  }),
  revoke: POST({
    url: "/admin/issued-credentials/{id}/revoke",
    returns: typeOf<void>(),
    path: typeOf<{ id: number }>(),
  }),
  findByToken: POST({
    url: "/admin/issued-credentials/by-token",
    returns: typeOf<IssuedCredentialAdminVO | null>(),
    body: typeOf<IssuedCredentialTokenForm>(),
  }),
});
