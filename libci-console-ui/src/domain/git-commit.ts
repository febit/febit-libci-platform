/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { GitCommitLiteVO, PipelineStatus } from "@/api/schema";

export const SHORT_SHA_LENGTH = 7;

/** Commit rows enriched with locally resolved pipeline state; not part of the GitCommitLiteVO wire contract. */
export type GitCommitRow = GitCommitLiteVO & {
  pipelineStatus?: PipelineStatus;
  pipelineIid?: number;
};
