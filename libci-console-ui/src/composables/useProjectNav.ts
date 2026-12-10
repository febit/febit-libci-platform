/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { useRouter } from "vue-router";
import { projectPipelinePath, projectSectionPath, projectSegmentOf } from "@/router/projectRoutes";
import { useProjectScope } from "./useProjectScope";

export function useProjectNav() {
  const router = useRouter();
  const project = useProjectScope();

  function targetOf(routeName: string): string {
    const fullPath = project.brief?.fullPath;
    return fullPath ? projectSectionPath(fullPath, projectSegmentOf(routeName)) : "";
  }

  function go(routeName: string): void {
    const target = targetOf(routeName);
    if (target) {
      void router.push(target);
    }
  }

  function goPipeline(pipelineId: number): void {
    const fullPath = project.brief?.fullPath;
    if (fullPath) {
      void router.push(projectPipelinePath(fullPath, pipelineId));
    }
  }

  // Same rules as go, so a link target and a click cannot drift.
  function pathOf(routeName: string): string {
    return targetOf(routeName);
  }

  return { go, goPipeline, pathOf };
}
