/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { AppError } from "@/shared/contract";
import type { ProjectLiteVO } from "@/api/schema";
import { defineStore } from "pinia";
import { ref } from "vue";
import { DashboardPinsApi } from "@/api";
import { useAuthStore } from "@/stores/auth";
import { usePinnedRows } from "@/shared/composables/usePinnedRows";
import { normalizeError } from "@/shared/http/error";

export const PIN_LIMIT = 9;

// Backend contract: writes rewrite the whole ordered list, not a delta.
export const usePinsStore = defineStore("pins", () => {
  const pinned = usePinnedRows<ProjectLiteVO>({
    limit: PIN_LIMIT,
    list: () => DashboardPinsApi.list(),
    write: body => DashboardPinsApi.set({ body: body as number[] }),
    messages: {
      pin: "feat.home.projects.feedback.pin.title",
      unpin: "feat.home.projects.feedback.unpin.title",
      pinLimit: "feat.home.projects.feedback.pinLimit.desc",
      pinFailed: "feat.home.projects.feedback.pinFailed.title",
      reorderFailed: "feat.home.projects.feedback.reorderFailed.title",
    },
  });

  const loaded = ref(false);
  const loadError = ref<AppError | null>(null);
  const auth = useAuthStore();
  let ownerToken: string | null = null;

  async function load(): Promise<void> {
    loadError.value = null;
    try {
      await pinned.load();
    } catch (e) {
      loadError.value = normalizeError(e);
      throw e;
    }
  }

  /** Pins belong to the signed-in account: a different token must not reuse the previous user's list. */
  function syncOwner(): void {
    if (ownerToken === auth.token) {
      return;
    }
    ownerToken = auth.token;
    loaded.value = false;
    loadError.value = null;
    pinned.reset();
  }

  async function ensureLoaded(): Promise<void> {
    syncOwner();
    if (loaded.value) {
      return;
    }
    loaded.value = true;
    try {
      await load();
    } catch {
      loaded.value = false;
    }
  }

  function reset(): void {
    ownerToken = auth.token;
    loaded.value = false;
    loadError.value = null;
    pinned.reset();
  }

  return {
    ...pinned,
    load,
    loadError,
    ensureLoaded,
    reload: load,
    reset,
  };
});
