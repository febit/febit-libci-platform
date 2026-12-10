/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
export const PROJECT_BASE = "/projects";
/** Route param carrying the project path; consumers read it by key so a rename is a single edit. */
export const PROJECT_FULL_PATH_PARAM = "fullPath";

export function projectHomePath(fullPath: string): string {
  return `${PROJECT_BASE}/${fullPath}/-`;
}

export function projectSectionPath(fullPath: string, section?: string): string {
  return section ? `${projectHomePath(fullPath)}/${section}` : projectHomePath(fullPath);
}

export function projectGitRepoPath(fullPath: string, gitRepoId: string | number): string {
  return projectSectionPath(fullPath, `git-repos/${gitRepoId}`);
}

export function projectPipelinePath(fullPath: string, pipelineId: string | number): string {
  return projectSectionPath(fullPath, `pipelines/${pipelineId}`);
}

export function projectRouteNameOf(section: string): string {
  return section || "home";
}

export function projectSegmentOf(routeName: string): string {
  return routeName === "home" ? "" : routeName;
}
