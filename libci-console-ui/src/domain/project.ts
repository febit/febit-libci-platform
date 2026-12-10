/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { ProjectUpdateForm, ProjectVisibilityForm, ProjectVO } from "@/api/schema";

export interface ProjectFormSeed {
  basic: ProjectUpdateForm;
  visibility: ProjectVisibilityForm;
}

export function projectFormsFromBrief(brief: ProjectVO): ProjectFormSeed {
  return {
    basic: { name: brief.name ?? "", description: brief.description ?? "" },
    visibility: { visibility: brief.visibility ?? "PRIVATE" },
  };
}
