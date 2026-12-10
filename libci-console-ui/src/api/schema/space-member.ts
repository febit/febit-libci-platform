/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { AccessVO } from "./project";

export interface ProjectSpaceMembershipVO {
  spaceId: number;
  admin: boolean;
  role: ProjectSpaceRole | null;
  accesses: AccessVO[];
}

export interface ProjectSpaceMemberUpdateForm {
  role: ProjectSpaceRole;
  exactly?: boolean;
}

export interface ProjectSpaceMemberVO {
  id?: number;
  spaceId?: number;
  accountId?: number;
  role?: ProjectSpaceRole | null;
  createdAt?: string;
  updatedAt?: string;
}

export interface ProjectSpaceMemberPatchForm {
  accountIds: number[];
  role: ProjectSpaceRole;
  exactly?: boolean;
}

export interface ProjectSpaceMemberIdListQuery {
  ids: number[];
}

export interface ProjectSpaceMemberFilter {
  q?: string;
  spaceId?: number;
  accountId?: number;
  roles?: string[];
}

export interface ProjectSpaceMemberRemoveForm {
  accountIds: number[];
}

export type ProjectSpaceRole = "OWNER" | "MAINTAINER" | "USER";
