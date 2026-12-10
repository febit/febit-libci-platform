/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { GitRepoLiteVO } from "./git-repo";
import type { ProjectLiteVO } from "./project";
import type { RunnerLiteVO } from "./runner";

export type IssuedCredentialSubjectType = "WEBHOOK" | "RUNNER" | "ACCOUNT";

export type IssuedCredentialScope = "PROJECT" | "GIT_REPO" | "ACCOUNT";

export interface IssuedCredentialAdminVO {
  id?: number;
  subjectType?: IssuedCredentialSubjectType;
  subjectId?: string;
  rotationGroup?: string | null;
  scopeType?: IssuedCredentialScope | null;
  scopeId?: string | null;
  name?: string;
  expiresAt?: string;
  signingKeyId?: string | null;
  createdAt?: string;
  createdBy?: string;
  revokedAt?: string | null;
  revokedBy?: string | null;
  lastUsedAt?: string | null;
  hitsLastHour?: number | null;
  project?: ProjectLiteVO | null;
  gitRepo?: GitRepoLiteVO | null;
  runner?: RunnerLiteVO | null;
}

export interface IssuedCredentialTokenForm {
  token: string;
}

export interface IssuedCredentialScopeQuery {
  scopeType: IssuedCredentialScope;
  scopeId: string;
}

export interface IssuedCredentialExpiringQuery {
  before: string;
}

export interface IssuedCredentialFilter {
  q?: string;
  revoked?: boolean | null;
  subjectType?: IssuedCredentialSubjectType | null;
  subjectId?: string | null;
  rotationGroup?: string | null;
  scopeType?: IssuedCredentialScope | null;
  scopeId?: string | null;
  signingKeyId?: string | null;
}
