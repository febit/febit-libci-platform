/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { AccountPermissionFilter, AccountPermissionVO, PermissionAuthorizeForm } from "@/api/schema";
import type { Page } from "@/shared/contract";

import { defineApi, GET, numericId, PATCH, POST, PUT, SEARCH, typeOf } from "@/shared/http/dsl";

/** UI filters may hold a raw route query / select value; the wire filter stays numeric. */
export type AccountPermissionFilterUi = Omit<AccountPermissionFilter, "accountId"> & {
  accountId?: string | number | null;
};

function accountPermissionFilterWire(f: AccountPermissionFilterUi): AccountPermissionFilter {
  const { accountId, ...rest } = f;
  if (accountId === undefined || accountId === null || accountId === "") {
    return rest;
  }
  return { ...rest, accountId: numericId(accountId) };
}

const accountIdTransform = { accountId: numericId };

export const AdminPermissionsApi = defineApi({
  list: GET({
    url: "/admin/permissions",
    returns: typeOf<string[]>(),
  }),
});

export const AdminAccountPermissionsApi = defineApi({
  search: SEARCH({
    url: "/admin/account-permissions/search",
    returns: typeOf<Page<AccountPermissionVO>>(),
    body: accountPermissionFilterWire,
  }),
  list: POST({
    url: "/admin/account-permissions/list",
    returns: typeOf<AccountPermissionVO[]>(),
    body: accountPermissionFilterWire,
  }),
  add: PATCH({
    url: "/admin/account-permissions/by-account/{accountId}",
    returns: typeOf<void>(),
    path: typeOf<{ accountId: string | number }>(),
    body: typeOf<PermissionAuthorizeForm>(),
    transform: accountIdTransform,
  }),
  set: PUT({
    url: "/admin/account-permissions/by-account/{accountId}",
    returns: typeOf<void>(),
    path: typeOf<{ accountId: string | number }>(),
    body: typeOf<PermissionAuthorizeForm>(),
    transform: accountIdTransform,
  }),
  remove: POST({
    url: "/admin/account-permissions/by-account/{accountId}/remove",
    returns: typeOf<void>(),
    path: typeOf<{ accountId: string | number }>(),
    body: typeOf<PermissionAuthorizeForm>(),
    transform: accountIdTransform,
  }),
});
