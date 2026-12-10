/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { PageSizeQuery } from "./page";
import type { PipelineLiteVO, PipelineStatus } from "./pipeline";

export interface HoldoutPipelinePageQuery extends PageSizeQuery {
  after?: string;
}

export interface HoldoutPipelineVO {
  pipelineId: number;
  status: PipelineStatus;
  stageCount: number;
  currentStageIid: number;
  initiatedAt: string;
  startedAt?: string | null;
  completedAt?: string | null;
  revision: number;
  pipeline?: PipelineLiteVO | null;
}
