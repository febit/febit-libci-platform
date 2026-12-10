/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
export interface CiVarNamespaceFilter {
  projectId: number;
  name?: string;
  tier?: string;
  protected?: boolean;
  requireApproval?: boolean;
}

export type Tier = "production" | "staging" | "testing" | "development" | "other";

export type CiVarNamespaceFlag = "protected" | "requireApproval";

export interface CiVarNamespaceBriefVO {
  id: number;
  projectId: number;
  name: string;
  tier: string;
  isProtected?: boolean;
  requireApproval?: boolean;
  autoStopAt?: string | null;
  description?: string | null;
  createdAt?: string;
  updatedAt?: string;
  createdBy?: string;
  updatedBy?: string;
}

export interface CiVarNamespaceUpsertForm {
  projectId: number;
  name: string;
  tier?: string;
  isProtected?: boolean;
  requireApproval?: boolean;
  autoStopAt?: number | null;
  description?: string | null;
}
