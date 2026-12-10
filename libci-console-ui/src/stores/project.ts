/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { ProjectVO } from "@/api/schema";
import { defineStore } from "pinia";
import { computed, ref } from "vue";

export const useProjectStore = defineStore("project", () => {
  const brief = ref<ProjectVO | null>(null);
  const pipelines = ref<{ byId: Record<string, { id: string; name: string }>; allIds: string[] }>({
    byId: {},
    allIds: [],
  });

  const fullPath = computed(() => brief.value?.fullPath ?? null);
  const spaceId = computed(() => brief.value?.spaceId ?? null);
  const projectId = computed(() => brief.value?.id ?? null);
  const name = computed(() => brief.value?.name ?? null);

  function initFromRoute(b: ProjectVO) {
    brief.value = b;
  }

  function reset() {
    brief.value = null;
    pipelines.value = { byId: {}, allIds: [] };
  }

  return {
    fullPath,
    spaceId,
    projectId,
    name,
    brief,
    pipelines,
    initFromRoute,
    reset,
  };
});
