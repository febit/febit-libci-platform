/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type {
  AvatarForm,
  ProjectAdminFilter,
  ProjectBasicVO,
  ProjectCreateForm,
  ProjectFilter,
  ProjectIdListQuery,
  ProjectMemberFilter,
  ProjectMemberPatchForm,
  ProjectMemberUpdateForm,
  ProjectMemberVO,
  ProjectPathForm,
  ProjectPathVO,
  ProjectUpdateForm,
  ProjectVisibilityForm,
  ProjectVisibilityVO,
  ProjectVO,
} from "@/api/schema";
import type { Page } from "@/shared/contract";

import { PROJECT_AVATAR_PATH } from "@/api/avatarPaths";
import { defineApi, DELETE, GET, LIST, POST, PUT, SEARCH, typeOf } from "@/shared/http/dsl";

export const ProjectsApi = defineApi({
  get: GET({
    url: "/projects/{id}",
    returns: typeOf<ProjectVO>(),
    path: typeOf<{ id: number }>(),
  }),
  list: LIST({
    url: "/projects/list",
    returns: typeOf<ProjectVO[]>(),
    body: typeOf<ProjectFilter>(),
  }),
  getByFullPath: GET({
    url: "/projects/by-path/{*fullPath}",
    returns: typeOf<ProjectVO>(),
    path: typeOf<{ fullPath: string }>(),
  }),
  create: POST({
    url: "/projects",
    returns: typeOf<ProjectVO>(),
    body: typeOf<ProjectCreateForm>(),
  }),
  search: SEARCH({
    url: "/projects/search",
    returns: typeOf<Page<ProjectVO>>(),
    body: typeOf<ProjectFilter>(),
  }),
  archive: POST({
    url: "/projects/{id}/archive",
    returns: typeOf<void>(),
    path: typeOf<{ id: number }>(),
  }),
  unarchive: POST({
    url: "/projects/{id}/unarchive",
    returns: typeOf<void>(),
    path: typeOf<{ id: number }>(),
  }),
  update: PUT({
    url: "/projects/{id}",
    returns: typeOf<ProjectVO>(),
    path: typeOf<{ id: number }>(),
    body: typeOf<ProjectUpdateForm>(),
  }),
  updateVisibility: PUT({
    url: "/projects/{id}/visibility",
    returns: typeOf<ProjectVO>(),
    path: typeOf<{ id: number }>(),
    body: typeOf<ProjectVisibilityForm>(),
  }),
  updatePath: PUT({
    url: "/projects/{id}/path",
    returns: typeOf<ProjectVO>(),
    path: typeOf<{ id: number }>(),
    body: typeOf<ProjectPathForm>(),
  }),
  setAvatar: PUT({
    url: PROJECT_AVATAR_PATH,
    returns: typeOf<ProjectVO>(),
    path: typeOf<{ id: number }>(),
    body: typeOf<AvatarForm>(),
  }),
  deleteAvatar: DELETE({
    url: PROJECT_AVATAR_PATH,
    returns: typeOf<void>(),
    path: typeOf<{ id: number }>(),
  }),
  deleteById: DELETE({
    url: "/projects/{id}",
    returns: typeOf<void>(),
    path: typeOf<{ id: number }>(),
  }),
});

export const AdminProjectsApi = defineApi({
  search: SEARCH({
    url: "/admin/projects/search",
    returns: typeOf<Page<ProjectVO>>(),
    body: typeOf<ProjectAdminFilter>(),
  }),
  update: PUT({
    url: "/admin/projects/{id}",
    returns: typeOf<ProjectBasicVO>(),
    path: typeOf<{ id: number }>(),
    body: typeOf<ProjectUpdateForm>(),
  }),
  updateVisibility: PUT({
    url: "/admin/projects/{id}/visibility",
    returns: typeOf<ProjectVisibilityVO>(),
    path: typeOf<{ id: number }>(),
    body: typeOf<ProjectVisibilityForm>(),
  }),
  updatePath: PUT({
    url: "/admin/projects/{id}/path",
    returns: typeOf<ProjectPathVO>(),
    path: typeOf<{ id: number }>(),
    body: typeOf<ProjectPathForm>(),
  }),
  archive: POST({
    url: "/admin/projects/{id}/archive",
    returns: typeOf<void>(),
    path: typeOf<{ id: number }>(),
  }),
  unarchive: POST({
    url: "/admin/projects/{id}/unarchive",
    returns: typeOf<void>(),
    path: typeOf<{ id: number }>(),
  }),
  deleteById: DELETE({
    url: "/admin/projects/{id}",
    returns: typeOf<void>(),
    path: typeOf<{ id: number }>(),
  }),
});

export const ProjectMembersApi = defineApi({
  // One write endpoint: the backend patches the member roles and returns the resulting VOs.
  patchMembers: POST({
    url: "/projects/{projectId}/members",
    returns: typeOf<ProjectMemberVO[]>(),
    path: typeOf<{ projectId: number }>(),
    body: typeOf<ProjectMemberPatchForm>(),
  }),
  list: GET({
    url: "/projects/{projectId}/members",
    returns: typeOf<ProjectMemberVO[]>(),
    path: typeOf<{ projectId: number }>(),
  }),
  search: SEARCH({
    url: "/projects/{projectId}/members/search",
    returns: typeOf<Page<ProjectMemberVO>>(),
    path: typeOf<{ projectId: number }>(),
    body: typeOf<ProjectMemberFilter>(),
  }),
  update: PUT({
    url: "/projects/{projectId}/members/{accountId}",
    returns: typeOf<ProjectMemberVO>(),
    path: typeOf<{ projectId: number; accountId: number }>(),
    body: typeOf<ProjectMemberUpdateForm>(),
  }),
  remove: DELETE({
    url: "/projects/{projectId}/members/{accountId}",
    returns: typeOf<void>(),
    path: typeOf<{ projectId: number; accountId: number }>(),
  }),
  batchRemove: DELETE({
    url: "/projects/{projectId}/members",
    returns: typeOf<void>(),
    path: typeOf<{ projectId: number }>(),
    query: typeOf<ProjectIdListQuery>(),
  }),
});
