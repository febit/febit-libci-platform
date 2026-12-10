/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type {
  RunnerBasicUpdateForm,
  RunnerBasicVO,
  RunnerCreateForm,
  RunnerFilter,
  RunnerLiteVO,
  RunnerMaintenanceForm,
  RunnerMaintenanceVO,
  RunnerStateVO,
  RunnerTokenVO,
  RunnerVO,
} from "@/api/schema";
import type { Page } from "@/shared/contract";

import { defineApi, DELETE, GET, PATCH, POST, PUT, SEARCH, typeOf } from "@/shared/http/dsl";

export const SystemRunnersApi = defineApi({
  search: SEARCH({
    url: "/system/runners/search",
    returns: typeOf<Page<RunnerVO>>(),
    body: typeOf<RunnerFilter>(),
  }),
  list: POST({
    url: "/system/runners/list",
    returns: typeOf<RunnerLiteVO[]>(),
    body: typeOf<RunnerFilter>(),
  }),
  find: GET({
    url: "/system/runners/{id}",
    returns: typeOf<RunnerVO>(),
    path: typeOf<{ id: number }>(),
  }),
  state: GET({
    url: "/system/runners/{id}/state",
    returns: typeOf<RunnerStateVO>(),
    path: typeOf<{ id: number }>(),
  }),
});

export const AdminSystemRunnersApi = defineApi({
  create: POST({
    url: "/admin/system/runners",
    returns: typeOf<RunnerVO>(),
    body: typeOf<RunnerCreateForm>(),
  }),
  updateBasic: PUT({
    url: "/admin/system/runners/{id}/basic",
    returns: typeOf<RunnerBasicVO>(),
    path: typeOf<{ id: number }>(),
    body: typeOf<RunnerBasicUpdateForm>(),
  }),
  updateMaintenance: PATCH({
    url: "/admin/system/runners/{id}/maintenance",
    returns: typeOf<RunnerMaintenanceVO>(),
    path: typeOf<{ id: number }>(),
    body: typeOf<RunnerMaintenanceForm>(),
  }),
  rotateToken: POST({
    url: "/admin/system/runners/{id}/token/rotate",
    returns: typeOf<RunnerTokenVO>(),
    path: typeOf<{ id: number }>(),
  }),
  remove: DELETE({
    url: "/admin/system/runners/{id}",
    returns: typeOf<void>(),
    path: typeOf<{ id: number }>(),
  }),
});

export const ProjectRunnersApi = defineApi({
  search: SEARCH({
    url: "/projects/{projectId}/runners/search",
    returns: typeOf<Page<RunnerVO>>(),
    path: typeOf<{ projectId: number }>(),
    body: typeOf<RunnerFilter>(),
  }),
  list: POST({
    url: "/projects/{projectId}/runners/list",
    returns: typeOf<RunnerLiteVO[]>(),
    path: typeOf<{ projectId: number }>(),
    body: typeOf<RunnerFilter>(),
  }),
  find: GET({
    url: "/projects/{projectId}/runners/{id}",
    returns: typeOf<RunnerVO>(),
    path: typeOf<{ projectId: number; id: number }>(),
  }),
  state: GET({
    url: "/projects/{projectId}/runners/{id}/state",
    returns: typeOf<RunnerStateVO>(),
    path: typeOf<{ projectId: number; id: number }>(),
  }),
  create: POST({
    url: "/projects/{projectId}/runners",
    returns: typeOf<RunnerVO>(),
    path: typeOf<{ projectId: number }>(),
    body: typeOf<RunnerCreateForm>(),
  }),
  updateBasic: PUT({
    url: "/projects/{projectId}/runners/{id}/basic",
    returns: typeOf<RunnerBasicVO>(),
    path: typeOf<{ projectId: number; id: number }>(),
    body: typeOf<RunnerBasicUpdateForm>(),
  }),
  updateMaintenance: PATCH({
    url: "/projects/{projectId}/runners/{id}/maintenance",
    returns: typeOf<RunnerMaintenanceVO>(),
    path: typeOf<{ projectId: number; id: number }>(),
    body: typeOf<RunnerMaintenanceForm>(),
  }),
  rotateToken: POST({
    url: "/projects/{projectId}/runners/{id}/token/rotate",
    returns: typeOf<RunnerTokenVO>(),
    path: typeOf<{ projectId: number; id: number }>(),
  }),
  remove: DELETE({
    url: "/projects/{projectId}/runners/{id}",
    returns: typeOf<void>(),
    path: typeOf<{ projectId: number; id: number }>(),
  }),
});

export const GitRepoRunnersApi = defineApi({
  search: SEARCH({
    url: "/git-repos/{repoId}/runners/search",
    returns: typeOf<Page<RunnerVO>>(),
    path: typeOf<{ repoId: string }>(),
    body: typeOf<RunnerFilter>(),
  }),
  list: POST({
    url: "/git-repos/{repoId}/runners/list",
    returns: typeOf<RunnerLiteVO[]>(),
    path: typeOf<{ repoId: string }>(),
    body: typeOf<RunnerFilter>(),
  }),
  find: GET({
    url: "/git-repos/{repoId}/runners/{id}",
    returns: typeOf<RunnerVO>(),
    path: typeOf<{ repoId: string; id: number }>(),
  }),
  state: GET({
    url: "/git-repos/{repoId}/runners/{id}/state",
    returns: typeOf<RunnerStateVO>(),
    path: typeOf<{ repoId: string; id: number }>(),
  }),
  rotateToken: POST({
    url: "/git-repos/{repoId}/runners/{id}/token/rotate",
    returns: typeOf<RunnerTokenVO>(),
    path: typeOf<{ repoId: string; id: number }>(),
  }),
  create: POST({
    url: "/git-repos/{repoId}/runners",
    returns: typeOf<RunnerVO>(),
    path: typeOf<{ repoId: string }>(),
    body: typeOf<RunnerCreateForm>(),
  }),
  updateBasic: PUT({
    url: "/git-repos/{repoId}/runners/{id}/basic",
    returns: typeOf<RunnerBasicVO>(),
    path: typeOf<{ repoId: string; id: number }>(),
    body: typeOf<RunnerBasicUpdateForm>(),
  }),
  updateMaintenance: PATCH({
    url: "/git-repos/{repoId}/runners/{id}/maintenance",
    returns: typeOf<RunnerMaintenanceVO>(),
    path: typeOf<{ repoId: string; id: number }>(),
    body: typeOf<RunnerMaintenanceForm>(),
  }),
  remove: DELETE({
    url: "/git-repos/{repoId}/runners/{id}",
    returns: typeOf<void>(),
    path: typeOf<{ repoId: string; id: number }>(),
  }),
  deregister: POST({
    url: "/git-repos/{repoId}/runners/deregister",
    returns: typeOf<void>(),
    path: typeOf<{ repoId: string }>(),
  }),
});
