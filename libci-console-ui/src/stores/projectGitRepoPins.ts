/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { GitRepoCardData } from "@/api/schema";
import type { AppError } from "@/shared/contract";
import type { PinId } from "@/shared/composables/usePinnedRows";
import { usePinnedRows } from "@/shared/composables/usePinnedRows";
import { defineStore } from "pinia";
import { ref } from "vue";
import { ProjectGitRepoPinsApi } from "@/api";
import { normalizeError } from "@/shared/http/error";
import { useAuthStore } from "@/stores/auth";

export const PROJECT_GIT_REPO_PIN_LIMIT = 12;

// Backend contract: writes rewrite the whole ordered list, not a delta.
export const useProjectGitRepoPinsStore = defineStore("projectGitRepoPins", () => {
  const loadedProjectId = ref<number | null>(null);
  const loadError = ref<AppError | null>(null);
  const auth = useAuthStore();
  let ownerToken: string | null = null;

  // The project id is captured at action entry: a queued write reading global state would hit the switched project.
  const pinned = usePinnedRows<GitRepoCardData, number>({
    limit: PROJECT_GIT_REPO_PIN_LIMIT,
    list: projectId => ProjectGitRepoPinsApi.list({ id: projectId }),
    write: (body, projectId) => ProjectGitRepoPinsApi.set({ id: projectId, body: body as number[] }),
    messages: {
      pin: "feat.projectGitRepos.feedback.pin.title",
      unpin: "feat.projectGitRepos.feedback.unpin.title",
      pinLimit: "feat.projectGitRepos.feedback.pinLimit.desc",
      pinFailed: "feat.projectGitRepos.feedback.pinFailed.title",
      reorderFailed: "feat.projectGitRepos.feedback.reorderFailed.title",
    },
  });

  let loadSeq = 0;
  let inFlight: { projectId: number; task: Promise<void> } | null = null;

  async function load(projectId: number): Promise<void> {
    const seq = ++loadSeq;
    loadError.value = null;
    try {
      await pinned.load(projectId);
      // A late response for a previous project must not claim the current loaded id.
      if (seq === loadSeq) {
        loadedProjectId.value = projectId;
      }
    } catch (e) {
      if (seq === loadSeq) {
        loadError.value = normalizeError(e);
      }
      throw e;
    }
  }

  function ensureLoaded(projectId: number): void {
    if (ownerToken !== auth.token) {
      ownerToken = auth.token;
      reset();
    }
    if (loadedProjectId.value === projectId) {
      return;
    }
    // Re-use only a request for the same project; a project switch starts its own load.
    if (inFlight?.projectId === projectId) {
      return;
    }
    const task = load(projectId)
      .catch(() => undefined)
      .finally(() => {
        if (inFlight?.task === task) {
          inFlight = null;
        }
      });
    inFlight = { projectId, task };
  }

  function reset(): void {
    loadSeq += 1;
    loadedProjectId.value = null;
    loadError.value = null;
    inFlight = null;
    ownerToken = auth.token;
    pinned.reset();
  }

  function togglePin(projectId: number, repo: GitRepoCardData): Promise<void> {
    return pinned.togglePin(repo, projectId);
  }

  function reorder(projectId: number, orderedIds: PinId[]): Promise<void> {
    return pinned.reorder(orderedIds, projectId);
  }

  return {
    loadError,
    rows: pinned.rows,
    loading: pinned.loading,
    ids: pinned.ids,
    isPinned: pinned.isPinned,
    load,
    ensureLoaded,
    togglePin,
    reorder,
    reset,
  };
});
