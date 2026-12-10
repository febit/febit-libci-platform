/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
export interface JobAttemptStub {
  pipelineId?: number;
  stageIid?: number;
  jobIid?: number;
  attempt?: number;
}

export type JobAttemptStatus =
  | "created"
  | "manual"
  | "pending"
  | "preparing"
  | "scheduled"
  | "delayed"
  | "running"
  | "canceling"
  | "skipped"
  | "canceled"
  | "failed"
  | "success";
