/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { PageSizeQuery } from "./page";
import type { ProjectMembershipVO } from "./project-member";
import type { ProjectSpaceLiteVO, Visibility } from "./space";

export interface ProjectIdListQuery {
  ids: number[];
}

export interface ProjectMemberIdListForm {
  projectIds: number[];
}

export interface ProjectActivityPageQuery extends PageSizeQuery {}

export interface ProjectActivityDailyQuery {
  days?: number;
}

export interface AccessVO {
  module?: ResourceType;
  value?: string;
}

export interface ProjectLiteVO {
  id?: number;
  name?: string;
  path?: string;
  fullPath?: string;
  spaceId?: number;
  visibility?: Visibility;
  archived?: boolean;
  description?: string;
  avatarRevision?: number;
  membership?: ProjectMembershipVO | null;
}

export interface ProjectUpdateForm {
  name?: string;
  description?: string;
}

export interface ProjectVisibilityForm {
  visibility: Visibility;
}

export interface ProjectPathForm {
  path: string;
}

export interface ProjectCreateForm {
  spaceId: number;
  name: string;
  path: string;
  visibility?: Visibility;
  description?: string;
  ownerSelf?: boolean;
  owners?: number[];
}

export interface ProjectActivityFilter {
  projectId?: number;
  beforeId?: string;
  afterId?: string;
  types?: ProjectActivityType[];
  actorTypes?: ActorType[];
  severities?: OperationSeverity[];
  objectTypes?: ProjectActivityObjectType[];
  actions?: OperationAction[];
  outcomes?: OperationOutcome[];
  from?: string;
  to?: string;
}

export interface ProjectActivityVO {
  id?: string;
  projectId?: number;
  type?: ProjectActivityType;
  action?: OperationAction;
  outcome?: OperationOutcome;
  severity?: OperationSeverity;
  actorType?: ActorType;
  actorRef?: string;
  actorName?: string;
  objectType?: ProjectActivityObjectType;
  objectId?: string;
  objectLabel?: string;
  sourceIp?: string;
  createdAt?: string;
  data?: Record<string, unknown>;
}

export interface ProjectActivityDaily {
  date: string;
  count: number;
}

export type ProjectActivityType =
  | "PROJECT_CREATED"
  | "PROJECT_UPDATED"
  | "PROJECT_PATH_CHANGED"
  | "PROJECT_ARCHIVED"
  | "PROJECT_UNARCHIVED"
  | "PROJECT_VISIBILITY_CHANGED"
  | "PROJECT_AVATAR_CHANGED"
  | "PROJECT_DELETED"
  | "PIPELINE_TRIGGERED"
  | "PIPELINE_SUCCEEDED"
  | "PIPELINE_FAILED"
  | "PIPELINE_CANCELED"
  | "JOB_MANUAL_CONFIRMED"
  | "JOB_MANUAL_REJECTED"
  | "JOB_RETRIED"
  | "JOB_CANCELED"
  | "MEMBER_ADDED"
  | "MEMBER_REMOVED"
  | "MEMBER_ROLE_CHANGED"
  | "VARIABLE_CREATED"
  | "VARIABLE_UPDATED"
  | "VARIABLE_DELETED"
  | "SETTING_CHANGED"
  | "GIT_REPO_LINKED"
  | "GIT_REPO_UNLINKED"
  | "GIT_REPO_ARCHIVED"
  | "GIT_REPO_UNARCHIVED"
  | "RUNNER_BOUND"
  | "RUNNER_UNBOUND"
  | "GIT_WEBHOOK_CREATED"
  | "GIT_WEBHOOK_UPDATED"
  | "GIT_WEBHOOK_DELETED";

/** Contract: names mirror backend OperationAction / OperationOutcome. */
export type OperationAction = "CREATE" | "READ" | "UPDATE" | "DELETE" | "EXECUTE";
export type OperationOutcome = "SUCCESS" | "FAILURE";
export type OperationSeverity = "NORMAL" | "ELEVATED" | "CRITICAL";
export type ProjectActivityObjectType =
  | "PROJECT"
  | "PIPELINE"
  | "JOB"
  | "MEMBER"
  | "VARIABLE"
  | "GIT_REPO"
  | "RUNNER"
  | "WEBHOOK";
/** Attribution terminus; mirrors the backend ActorType wire values. */
export type ActorType = "USER" | "BOT" | "EXTERNAL" | "SYSTEM" | "ANONYMOUS";

export interface ProjectFilter {
  q?: string;
  spaceId?: number;
  /** Contract: descendants included. */
  spaceIds?: number[];
  path?: string;
  visibilities?: Visibility[];
  fullPath?: string;
}

export type ResourceType =
  | "SPACE"
  | "PROJECT"
  | "PIPELINE_PLAN"
  | "RUNNER"
  | "GIT_REPO"
  | "JOB"
  | "PIPELINE"
  | "STAGE"
  | "JOB_ATTEMPT"
  | "GIT_WEBHOOK";

export type ProjectRole = "MAINTAINER" | "OWNER" | "DEVELOPER" | "VIEWER";

export interface ProjectBasicVO {
  name?: string | null;
  description?: string | null;
}

export interface ProjectVisibilityVO {
  visibility: Visibility;
}

export interface ProjectPathVO {
  path: string;
}

export interface ProjectVO {
  id: number;
  name: string;
  path: string;
  fullPath: string;
  spaceId: number;
  rootSpaceId: number;
  visibility: Visibility;
  archived: boolean;
  avatarRevision: number;
  description: string;
  createdAt: string;
  updatedAt: string;
  createdBy: string;
  updatedBy: string;
  deletedAt?: string | null;
  deletedBy?: string | null;
  membership?: ProjectMembershipVO | null;
  space?: ProjectSpaceLiteVO | null;
  starred: boolean;
}

export interface ProjectAdminFilter {
  q?: string;
  spaceId?: number;
  spaceIds?: number[];
  path?: string;
  visibilities?: Visibility[];
  fullPath?: string;
  isDeleted?: boolean;
}
