/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { GitRepoBrief, ProjectLiteVO } from "@/api/schema";
import { defineApi, GET, PUT, typeOf } from "@/shared/http/dsl";

export const DashboardPinsApi = defineApi({
  list: GET({
    url: "/pins/dashboard/projects",
    returns: typeOf<ProjectLiteVO[]>(),
  }),
  set: PUT({
    url: "/pins/dashboard/projects",
    returns: typeOf<void>(),
    body: typeOf<number[]>(),
  }),
});

export const ProjectGitRepoPinsApi = defineApi({
  list: GET({
    url: "/pins/projects/{id}/git-repos",
    returns: typeOf<GitRepoBrief[]>(),
    path: typeOf<{ id: number }>(),
  }),
  set: PUT({
    url: "/pins/projects/{id}/git-repos",
    returns: typeOf<void>(),
    path: typeOf<{ id: number }>(),
    body: typeOf<number[]>(),
  }),
});
