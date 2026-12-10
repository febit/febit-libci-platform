/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { AccessVO, ProjectRole } from "./project";

export interface ProjectMembershipVO {
  projectId?: number;
  admin?: boolean;
  roles?: ProjectRole[];
  accesses?: AccessVO[];
}

export interface ProjectMemberUpdateForm {
  roles: ProjectRole[];
  exactly?: boolean;
}

export interface ProjectMemberVO {
  id?: number;
  projectId?: number;
  accountId?: number;
  roles?: ProjectRole[];
  createdAt?: string;
  updatedAt?: string;
}

export interface ProjectMemberFilter {
  projectId?: number;
  accountId?: number;
  roles?: ProjectRole[];
}

export interface ProjectMemberPatchForm {
  accountIds: number[];
  roles: ProjectRole[];
  exactly?: boolean;
}
