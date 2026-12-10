/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { AccountVO, ProjectSpaceVO, ProjectVO } from "@/api/schema";
import type { AvatarCrop, AvatarKind } from "@/api/schema/avatar";
import { PROJECT_AVATAR_PATH, PROJECT_SPACE_AVATAR_PATH } from "@/api/avatarPaths";
import { apiBase } from "@/config/env";
import { expandUrl } from "@/shared/http/url";
import { ProjectsApi } from "@/api/project";
import { ProjectSpacesApi } from "@/api/space";
import { UserAvatarApi } from "@/api/user";

export type AvatarApplied = AccountVO | ProjectVO | ProjectSpaceVO;

interface AvatarEndpoints {
  derived: (id: number) => string;
  original: (id: number) => string;
  upload: (id: number) => string;
  meta: (id: number) => string;
  set: (id: number, crop: AvatarCrop) => Promise<AvatarApplied>;
  remove: (id: number) => Promise<void>;
}

export const AVATAR_ENDPOINTS: Record<AvatarKind, AvatarEndpoints> = {
  "account": {
    derived: id => `${apiBase}/accounts/${id}/avatar`,
    original: () => `${apiBase}/user/avatar/original`,
    upload: () => "/user/avatar/uploads",
    meta: () => "/user/avatar/meta",
    set: (_id, crop) => UserAvatarApi.set({ body: { crop } }),
    remove: () => UserAvatarApi.delete(),
  },
  "project": {
    derived: id => `${apiBase}${expandUrl(PROJECT_AVATAR_PATH, { id }).path}`,
    original: id => `${apiBase}/projects/${id}/avatar/original`,
    upload: id => `/projects/${id}/avatar/uploads`,
    meta: id => `/projects/${id}/avatar/meta`,
    set: (id, crop) => ProjectsApi.setAvatar({ id, body: { crop } }),
    remove: id => ProjectsApi.deleteAvatar({ id }),
  },
  "project-space": {
    derived: id => `${apiBase}${expandUrl(PROJECT_SPACE_AVATAR_PATH, { id }).path}`,
    original: id => `${apiBase}/project-spaces/${id}/avatar/original`,
    upload: id => `/project-spaces/${id}/avatar/uploads`,
    meta: id => `/project-spaces/${id}/avatar/meta`,
    set: (id, crop) => ProjectSpacesApi.setAvatar({ id, body: { crop } }),
    remove: id => ProjectSpacesApi.deleteAvatar({ id }),
  },
};
