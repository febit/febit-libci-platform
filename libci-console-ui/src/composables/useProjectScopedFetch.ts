/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { projectNotLoadedError } from "@/shared/http/error";
import type { FetchHandle } from "@/shared/composables/useFetch";
import { useFetch } from "@/shared/composables/useFetch";
import type { Source } from "@/shared/source";
import { useProjectScope } from "@/composables";

export type ProjectScopedSourceFactory<T> = (projectId: number) => Source<T>;

/** Throws when the project is not loaded (e.g. a child route entered directly); useFetch renders the error state. */
export function useProjectScopedFetch<T>(
  factory: ProjectScopedSourceFactory<T>,
  opts: { errorsToCaller?: boolean } = {},
): FetchHandle<T> {
  const project = useProjectScope();
  return useFetch<T>(
    () => {
      const brief = project.brief;
      if (!brief) {
        throw projectNotLoadedError();
      }
      return factory(brief.id);
    },
    { refreshOn: { sources: () => project.brief, enabled: () => !!project.brief }, ...opts },
  );
}
