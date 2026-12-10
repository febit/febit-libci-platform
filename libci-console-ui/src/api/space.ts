/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type {
  AvatarForm,
  ProjectSpaceAdminFilter,
  ProjectSpaceBasicVO,
  ProjectSpaceCreateForm,
  ProjectSpaceFilter,
  ProjectSpaceMemberFilter,
  ProjectSpaceMemberIdListQuery,
  ProjectSpaceMemberPatchForm,
  ProjectSpaceMembershipVO,
  ProjectSpaceMemberUpdateForm,
  ProjectSpaceMemberVO,
  ProjectSpaceMoveForm,
  ProjectSpacePathForm,
  ProjectSpaceUpdateForm,
  ProjectSpaceVisibilityForm,
  ProjectSpaceVO,
} from "@/api/schema";
import type { Page } from "@/shared/contract";

import { PROJECT_SPACE_AVATAR_PATH } from "@/api/avatarPaths";
import { defineApi, DELETE, GET, LIST, POST, PUT, SEARCH, typeOf } from "@/shared/http/dsl";

export const ProjectSpacesApi = defineApi({
  get: GET({
    url: "/project-spaces/{id}",
    returns: typeOf<ProjectSpaceVO>(),
    path: typeOf<{ id: number }>(),
  }),
  search: SEARCH({
    url: "/project-spaces/search",
    returns: typeOf<Page<ProjectSpaceVO>>(),
    body: typeOf<ProjectSpaceFilter>(),
  }),
  myMembership: GET({
    url: "/project-spaces/{id}/my-membership",
    returns: typeOf<ProjectSpaceMembershipVO>(),
    path: typeOf<{ id: number }>(),
  }),
  listAdmins: GET({
    url: "/project-spaces/{id}/admins",
    returns: typeOf<ProjectSpaceMemberVO[]>(),
    path: typeOf<{ id: number }>(),
  }),
  list: LIST({
    url: "/project-spaces/list",
    returns: typeOf<ProjectSpaceVO[]>(),
    body: typeOf<ProjectSpaceFilter>(),
  }),
  getByFullPath: GET({
    url: "/project-spaces/by-path/{*fullPath}",
    returns: typeOf<ProjectSpaceVO>(),
    path: typeOf<{ fullPath: string }>(),
  }),
  create: POST({
    url: "/project-spaces",
    returns: typeOf<ProjectSpaceVO>(),
    body: typeOf<ProjectSpaceCreateForm>(),
  }),
  update: PUT({
    url: "/project-spaces/{id}",
    returns: typeOf<ProjectSpaceVO>(),
    path: typeOf<{ id: number }>(),
    body: typeOf<ProjectSpaceUpdateForm>(),
  }),
  updateVisibility: PUT({
    url: "/project-spaces/{id}/visibility",
    returns: typeOf<ProjectSpaceVO>(),
    path: typeOf<{ id: number }>(),
    body: typeOf<ProjectSpaceVisibilityForm>(),
  }),
  updatePath: PUT({
    url: "/project-spaces/{id}/path",
    returns: typeOf<ProjectSpaceVO>(),
    path: typeOf<{ id: number }>(),
    body: typeOf<ProjectSpacePathForm>(),
  }),
  setAvatar: PUT({
    url: PROJECT_SPACE_AVATAR_PATH,
    returns: typeOf<ProjectSpaceVO>(),
    path: typeOf<{ id: number }>(),
    body: typeOf<AvatarForm>(),
  }),
  deleteAvatar: DELETE({
    url: PROJECT_SPACE_AVATAR_PATH,
    returns: typeOf<void>(),
    path: typeOf<{ id: number }>(),
  }),
  move: POST({
    url: "/project-spaces/{id}/move",
    returns: typeOf<ProjectSpaceVO>(),
    path: typeOf<{ id: number }>(),
    body: typeOf<ProjectSpaceMoveForm>(),
  }),
});

export const AdminProjectSpacesApi = defineApi({
  create: POST({
    url: "/admin/project-spaces",
    returns: typeOf<ProjectSpaceVO>(),
    body: typeOf<ProjectSpaceCreateForm>(),
  }),
  search: SEARCH({
    url: "/admin/project-spaces/search",
    returns: typeOf<Page<ProjectSpaceVO>>(),
    body: typeOf<ProjectSpaceAdminFilter>(),
  }),
  list: LIST({
    url: "/admin/project-spaces/list",
    returns: typeOf<ProjectSpaceVO[]>(),
    body: typeOf<ProjectSpaceAdminFilter>(),
  }),
  update: PUT({
    url: "/admin/project-spaces/{id}",
    returns: typeOf<ProjectSpaceBasicVO>(),
    path: typeOf<{ id: number }>(),
    body: typeOf<ProjectSpaceUpdateForm>(),
  }),
  move: POST({
    url: "/admin/project-spaces/{id}/move",
    returns: typeOf<void>(),
    path: typeOf<{ id: number }>(),
    body: typeOf<ProjectSpaceMoveForm>(),
  }),
  remove: DELETE({
    url: "/admin/project-spaces/{id}",
    returns: typeOf<void>(),
    path: typeOf<{ id: number }>(),
  }),
});

export const ProjectSpaceMembersApi = defineApi({
  list: GET({
    url: "/project-spaces/{spaceId}/members",
    returns: typeOf<ProjectSpaceMemberVO[]>(),
    path: typeOf<{ spaceId: number }>(),
  }),
  search: SEARCH({
    url: "/project-spaces/{spaceId}/members/search",
    returns: typeOf<Page<ProjectSpaceMemberVO>>(),
    path: typeOf<{ spaceId: number }>(),
    body: typeOf<ProjectSpaceMemberFilter>(),
  }),
  patchMembers: POST({
    url: "/project-spaces/{spaceId}/members",
    returns: typeOf<ProjectSpaceMemberVO[]>(),
    path: typeOf<{ spaceId: number }>(),
    body: typeOf<ProjectSpaceMemberPatchForm>(),
  }),
  update: PUT({
    url: "/project-spaces/{spaceId}/members/{accountId}",
    returns: typeOf<ProjectSpaceMemberVO>(),
    path: typeOf<{ spaceId: number; accountId: number }>(),
    body: typeOf<ProjectSpaceMemberUpdateForm>(),
  }),
  remove: DELETE({
    url: "/project-spaces/{spaceId}/members/{accountId}",
    returns: typeOf<void>(),
    path: typeOf<{ spaceId: number; accountId: number }>(),
  }),
  batchRemove: DELETE({
    url: "/project-spaces/{spaceId}/members",
    returns: typeOf<void>(),
    path: typeOf<{ spaceId: number }>(),
    query: typeOf<ProjectSpaceMemberIdListQuery>(),
  }),
});
