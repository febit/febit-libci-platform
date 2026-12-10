/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { MaybeRefOrGetter } from "vue";
import { toValue, watch, watchEffect } from "vue";
import { useRoute } from "vue-router";

export const SITE_TITLE = "LibCI";
export const DEFAULT_TITLE = `${SITE_TITLE} Platform`;

export function usePageTitle(title: MaybeRefOrGetter<string | null | undefined>): void {
  const route = useRoute();
  const apply = () => {
    const t = toValue(title);
    document.title = t && t.length > 0 ? `${t} | ${SITE_TITLE}` : DEFAULT_TITLE;
  };
  watchEffect(apply);
  watch(() => route.fullPath, apply);
}
