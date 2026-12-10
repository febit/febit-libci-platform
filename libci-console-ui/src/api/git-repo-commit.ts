/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { GitCommitLiteVO, GitCommitQueryForm } from "@/api/schema";
import type { Page } from "@/shared/contract";
import { defineApi, SEARCH, typeOf } from "@/shared/http/dsl";

export const GitRepoCommitApi = defineApi({
  search: SEARCH({
    url: "/git-repos/{repoId}/commits/search",
    returns: typeOf<Page<GitCommitLiteVO>>(),
    path: typeOf<{ repoId: string }>(),
    body: typeOf<GitCommitQueryForm>(),
  }),
});
