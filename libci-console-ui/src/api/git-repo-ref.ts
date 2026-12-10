/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { GitRefListQuery, GitRefListVO, GitRefQueryForm } from "@/api/schema";
import { defineApi, POST, typeOf } from "@/shared/http/dsl";

export const GitRepoRefApi = defineApi({
  list: POST({
    url: "/git-repos/{repoId}/refs/list",
    returns: typeOf<GitRefListVO>(),
    path: typeOf<{ repoId: string }>(),
    query: typeOf<GitRefListQuery>(),
    body: typeOf<GitRefQueryForm>(),
  }),
});
