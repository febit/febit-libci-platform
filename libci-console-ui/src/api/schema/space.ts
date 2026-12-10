/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { ProjectSpaceMembershipVO } from "./space-member";

export interface ProjectSpaceLiteVO {
  id: number;
  name: string;
  path: string;
  fullPath: string;
  parentId?: number | null;
  visibility: Visibility;
  avatarRevision: number;
  membership?: ProjectSpaceMembershipVO | null;
}

export interface ProjectSpaceUpdateForm {
  name?: string;
  description?: string;
}

export interface ProjectSpaceVisibilityForm {
  visibility: Visibility;
}

export interface ProjectSpacePathForm {
  path: string;
}

export interface ProjectSpaceCreateForm {
  name: string;
  path: string;
  visibility?: Visibility;
  parentId?: number;
  description?: string;
  ownerSelf?: boolean;
  owners?: number[];
}

export interface ProjectSpaceMoveForm {
  parentId?: number;
}

export interface ProjectSpaceFilter {
  q?: string;
  parentId?: number;
  path?: string;
  visibilities?: Visibility[];
  fullPath?: string;
}

export type Visibility = "PRIVATE" | "INTERNAL" | "PUBLIC";

export interface ProjectSpaceBasicVO {
  id: number;
  name?: string | null;
  description?: string | null;
}

export interface ProjectSpaceVO {
  id: number;
  name: string;
  path: string;
  fullPath: string;
  parentId?: number | null;
  visibility: Visibility;
  avatarRevision: number;
  description: string;
  parentIds?: number[] | null;
  createdAt: string;
  updatedAt: string;
  createdBy: string;
  updatedBy: string;
  deletedAt?: string | null;
  deletedBy?: string | null;
  membership?: ProjectSpaceMembershipVO | null;
}

export interface AccessBrief {
  module: string;
  value: string;
}

export interface ProjectSpaceAdminFilter {
  isDeleted?: boolean;
  q?: string;
  parentId?: number;
  path?: string;
  visibilities?: Visibility[];
  fullPath?: string;
}
