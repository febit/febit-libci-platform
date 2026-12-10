/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { computed, ref } from "vue";
import { fromPromise } from "@/shared/source";
import { useFetch } from "./useFetch";

export interface RemoteCandidatesOptions<T> {
  /** Search shape (scope, page size) belongs to the caller; only the query changes per keystroke. */
  run: (query: string) => Promise<T[]>;
}

/**
 * Remote-search dropdown state: the list stays empty until the first open (or first keystroke) fires the search.
 */
export function useRemoteCandidates<T>({ run }: RemoteCandidatesOptions<T>) {
  const keyword = ref("");
  const hasSearched = ref(false);

  const handle = useFetch<T[]>(ctx => fromPromise(run(ctx.query ?? "")), {
    immediate: false,
    onSuccess: () => {
      hasSearched.value = true;
    },
  });

  const rows = computed<T[]>(() => handle.lastData.value ?? []);
  const loading = computed(() => handle.loading.value);

  function load(query: string) {
    void handle.run({ query });
  }

  function onShow(shown: boolean) {
    if (shown && !hasSearched.value) {
      // Do not set hasSearched here: only onSuccess may, or a failed first open locks the dropdown empty forever.
      load(keyword.value);
    }
  }

  function onSearch(query: string) {
    keyword.value = query;
    load(query);
  }

  return { keyword, rows, loading, load, onShow, onSearch };
}
