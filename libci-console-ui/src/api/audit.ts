/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { KeysetPage, SysAuditAdminVO, SysAuditFilter, SysAuditPageQuery } from "@/api/schema";
import { defineApi, SEARCH, typeOf } from "@/shared/http/dsl";

export const SysAuditsApi = defineApi({
  search: SEARCH({
    url: "/admin/audits/search",
    returns: typeOf<KeysetPage<SysAuditAdminVO>>(),
    query: typeOf<SysAuditPageQuery>(),
    body: typeOf<SysAuditFilter>(),
  }),
});
