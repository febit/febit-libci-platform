/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { GitInstanceLiteVO } from "./git-instance";
import type { IssuedCredentialScope, IssuedCredentialSubjectType } from "./issued-credential";
import type { PageSizeQuery } from "./page";
import type { PipelineLiteVO } from "./pipeline";
import type { ProjectLiteVO } from "./project";

export interface WebhookEventPageQuery extends PageSizeQuery {}

export interface GitRepoLiteVO {
  id: number;
  projectId: number;
  instanceId: number;
  instance?: GitInstanceLiteVO | null;
  name: string | null;
  path: string;
}

export interface GitRepoSourceAttrsForm {
  repoId?: number;
  namespaceId?: number;
  namespacePath?: string;
  rootNamespaceId?: number;
  rootNamespacePath?: string;
  orgId?: number;
  orgPath?: string;
  homeUrl?: string;
}

export interface GitRepoSshKeyCredentialInput {
  privateKey: string;
  passphrase?: string | null;
}

export interface GitRepoPasswordCredentialInput {
  username: string;
  password: string;
  issuedAt?: string | null;
  expiresAt?: string | null;
}

export type SshKeyAlgorithm = "RSA" | "ECDSA" | "ED25519" | "ED448";

/** Contract: never the ciphertext. */
export interface SshKeyCredentialVO {
  type?: SshKeyAlgorithm | null | undefined;
}

/** Contract: never the ciphertext. */
export interface PasswordCredentialVO {
  username?: string | null;
  issuedAt?: string | null;
  expiresAt?: string | null;
}

export interface IssuedCredentialVO {
  id?: number;
  name?: string | null;
  subjectType?: IssuedCredentialSubjectType | null;
  subjectId?: string | null;
  scopeType?: IssuedCredentialScope | null;
  scopeId?: string | null;
  expiresAt?: string | null;
}

export interface GitRepoBasicForm {
  name?: string;
  path: string;
  description?: string;
  cmdbUid?: string;
}

export interface GitRepoUrlsForm {
  ssh?: string;
  http?: string;
  https?: string;
}

export interface GitRepoBasicVO {
  name?: string | null;
  path: string;
  description?: string | null;
  cmdbUid?: string | null;
}

export interface GitRepoSourceAttrsVO {
  repoId?: number | null;
  namespaceId?: number | null;
  namespacePath?: string | null;
  rootNamespaceId?: number | null;
  rootNamespacePath?: string | null;
  orgId?: number | null;
  orgPath?: string | null;
  homeUrl?: string | null;
}

export interface GitRepoUrlsVO {
  ssh?: string | null;
  http?: string | null;
  https?: string | null;
}

export interface GitRepoCreateForm {
  instanceId: number;
  name?: string;
  path: string;
  urlSsh?: string;
  urlHttp?: string;
  urlHttps?: string;
  cmdbUid?: string;
  description?: string;
  sourceAttrs?: GitRepoSourceAttrsForm;
  sshKeyCredential?: GitRepoSshKeyCredentialInput;
  passwordCredential?: GitRepoPasswordCredentialInput;
}

export interface GitRepoFilter {
  q?: string;
  projectId?: number;
  instanceId?: number;
  path?: string;
  archived?: boolean;
}

export interface GitRepoAdminFilter {
  isDeleted?: boolean;
  q?: string;
  projectId?: number;
  instanceId?: number;
  archived?: boolean;
  createdAfter?: string;
  createdBefore?: string;
}

export interface GitRepoAdminVO {
  id: number;
  name?: string | null;
  path: string;
  description?: string | null;
  cmdbUid?: string | null;
  defaultBranch?: string | null;
  projectId: number;
  project?: ProjectLiteVO | null;
  instanceId: number;
  instance?: GitInstanceLiteVO | null;
  sourceRepoId?: number | null;
  namespaceId?: number | null;
  namespacePath?: string | null;
  rootNamespaceId?: number | null;
  rootNamespacePath?: string | null;
  orgId?: number | null;
  orgPath?: string | null;
  archived?: boolean;
  createdAt: string;
  createdBy: string;
  updatedAt: string;
  updatedBy: string;
  deletedAt?: string | null;
  deletedBy?: string | null;
  homeUrl?: string | null;
  urlSsh?: string | null;
  urlHttp?: string | null;
  urlHttps?: string | null;
}

export interface GitRepoBrief {
  id: number;
  projectId: number;
  instanceId: number;
  instance?: GitInstanceLiteVO | null;
  sourceRepoId: number | null;
  name: string | null;
  path: string;
  namespaceId: number | null;
  namespacePath?: string | null;
  rootNamespaceId: number | null;
  rootNamespacePath?: string | null;
  orgId: number | null;
  orgPath?: string | null;
  homeUrl?: string | null;
  urlSsh?: string | null;
  urlHttp?: string | null;
  urlHttps?: string | null;
  cmdbUid?: string | null;
  description?: string | null;
  /** Short name of the default branch. */
  defaultBranch?: string | null;
  archived?: boolean;
  archivedAt?: string | null;
  archivedBy?: string | null;
  createdAt: string;
  updatedAt: string;
  createdBy: string;
  updatedBy: string;
  deletedAt?: string | null;
  deletedBy?: string | null;
  project?: ProjectLiteVO | null;
  starred?: boolean;
  /** Contract: absent from the `ProjectGitReposApi.list` lite VO — read it via `search`. */
  sshKeyCredential?: SshKeyCredentialVO | null;
  passwordCredential?: PasswordCredentialVO | null;
}

export interface GitRepoCardData {
  id: number;
  projectId: number;
  name: string | null;
  path: string;
  description?: string | null;
  instance?: GitInstanceLiteVO | null;
  starred?: boolean;
  instanceId?: number;
  orgPath?: string | null;
  /** Mirrors GitRepoBrief so the card can expose the archive / unarchive entry. */
  archived?: boolean;
}

export interface ProtectedRef {
  pattern: string;
  matchType: "EXACT" | "PREFIX" | "ANT" | "REGEX";
}

export type GitEventKind =
  | "push"
  | "tag_created"
  | "tag_removed"
  | "merge_request_opened"
  | "merge_request_updated"
  | "merge_request_merged"
  | "command";

export interface GitWebhook {
  webhookId: number;
  repoId: number;
  projectId: number;
  name: string;
  enabled: boolean;
  events: GitEventKind[];
  refsInclude: ProtectedRef[];
  refsExclude: ProtectedRef[];
  url?: string | null;
}

export interface GitWebhookConfigVO {
  webhookId: number;
  name: string;
  events?: GitEventKind[] | null;
  refsInclude?: ProtectedRef[] | null;
  refsExclude?: ProtectedRef[] | null;
}

export interface GitWebhookTokenVO {
  url?: string;
  token?: string;
  tokenExpiresAt?: string;
}

/** Three-state verdict of the ref filter, computed by the backend only. */
export type ProtectedRefClassification = "INCLUDE" | "EXCLUDE" | "NONE";

export interface GitWebhookPreviewForm {
  refsInclude?: ProtectedRef[];
  refsExclude?: ProtectedRef[];
  ref: string;
}

export interface GitWebhookPreviewVO {
  result: ProtectedRefClassification;
  invalidRegex: boolean;
}

export interface GitWebhookUpdateForm {
  name?: string;
  events?: GitEventKind[];
  refsInclude?: ProtectedRef[];
  refsExclude?: ProtectedRef[];
}

export interface GitWebhookCreateForm {
  name?: string;
  enabled: boolean;
  /** Contract: omitted = backend default (all), explicit empty array = none. */
  events?: GitEventKind[];
  refsInclude?: ProtectedRef[];
  refsExclude?: ProtectedRef[];
}

export interface GitWebhookFilter {
  q?: string;
  repoId?: number;
}

export interface GitWebhookAdminFilter {
  isDeleted?: boolean;
  q?: string;
  repoId?: number;
  enabled?: boolean;
  createdAfter?: string;
  createdBefore?: string;
}

export interface GitWebhookAdminVO extends GitWebhook {
  createdAt: string;
  updatedAt: string;
  createdBy: string;
  updatedBy: string;
}

export interface GitEventLogFilter {
  webhookId?: number;
  beforeId?: string;
  afterId?: string;
  from?: string;
  to?: string;
}

export type GitEventDecision =
  | "OK"
  | "DISABLED"
  | "IGNORED"
  | "FILTERED"
  | "TOKEN_STALE"
  | "BOUND_MISMATCH"
  | "INVALID"
  | "FAILED";

export interface GitEventLogVO {
  id: string;
  projectId: number;
  repoId?: number;
  webhookId: number;
  kind?: string | null;
  ref?: string | null;
  decision: GitEventDecision;
  responseHttpStatus: number;
  responseError?: string | null;
  deliveryId?: string | null;
  traceId: string;
  originalKind?: string | null;
  createdAt: string;
  occurredAt?: string | null;
  pipeline?: PipelineLiteVO | null;
}
