/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
export interface AdminOverviewCountsVO {
  projectSpaces: number;
  projects: number;
  gitRepos: number;
  pipelines: number;
  jobs: number;
  accounts: number;
  gitInstances: number;
  runners: number;
  systemCiVariables: number;
  holdoutPipelines: number;
}

export interface AdminOverviewRunnerMaintenanceVO {
  enabled: number;
  paused: number;
  locked: number;
  deregistered: number;
}
