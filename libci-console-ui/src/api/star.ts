/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { defineApi, DELETE, PUT, typeOf } from "@/shared/http/dsl";

export const ProjectStarsApi = defineApi({
  add: PUT({
    url: "/projects/{projectId}/star",
    returns: typeOf<void>(),
    path: typeOf<{ projectId: number }>(),
  }),
  remove: DELETE({
    url: "/projects/{projectId}/star",
    returns: typeOf<void>(),
    path: typeOf<{ projectId: number }>(),
  }),
});

export const GitRepoStarsApi = defineApi({
  add: PUT({
    url: "/git-repos/{repoId}/star",
    returns: typeOf<void>(),
    path: typeOf<{ repoId: string }>(),
  }),
  remove: DELETE({
    url: "/git-repos/{repoId}/star",
    returns: typeOf<void>(),
    path: typeOf<{ repoId: string }>(),
  }),
});
