/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { AccountPublicVO } from "@/api/schema";
import { defineStore } from "pinia";
import { reactive } from "vue";
import { AccountsApi } from "@/api";
import { logger } from "@/shared/utils/logger";

// A "not found" answer goes stale: the account may be created moments later by another flow.
const MISSING_TTL_MS = 60_000;

export const useAccountBriefStore = defineStore("accountBrief", () => {
  const cache = reactive(new Map<number, AccountPublicVO>());
  const missingAtById = reactive(new Map<number, number>());
  const inFlight = new Map<string, Promise<void>>();

  function isMissing(id: number): boolean {
    const at = missingAtById.get(id);
    if (at == null) {
      return false;
    }
    if (Date.now() - at < MISSING_TTL_MS) {
      return true;
    }
    missingAtById.delete(id);
    return false;
  }

  function invalidate(id: number): void {
    missingAtById.delete(id);
  }

  function byId(id: number | null | undefined): AccountPublicVO | undefined {
    return id == null ? undefined : cache.get(id);
  }

  function seed(brief: AccountPublicVO): void {
    if (brief.id != null) {
      cache.set(brief.id, brief);
    }
  }

  async function ensure(ids: Iterable<number>): Promise<void> {
    const seen = new Set<number>();
    const todo: number[] = [];
    for (const id of ids) {
      if (id == null || cache.has(id) || isMissing(id) || seen.has(id)) {
        continue;
      }
      seen.add(id);
      todo.push(id);
    }
    if (todo.length === 0) {
      return;
    }

    const key = [...todo].sort((a, b) => a - b).join(",");
    const pending = inFlight.get(key);
    if (pending) {
      return pending;
    }

    const task = AccountsApi.briefs({ body: { ids: todo } })
      .then(list => {
        const got = new Set<number>();
        for (const a of list) {
          if (a.id != null) {
            cache.set(a.id, a);
            got.add(a.id);
          }
        }
        for (const id of todo) {
          if (!got.has(id)) {
            missingAtById.set(id, Date.now());
          }
        }
      })
      .catch((e: unknown) => {
        // A transport failure must not be cached as "missing": the next call should retry.
        logger.warn("accountBrief", "Failed to load account briefs", e);
      })
      .finally(() => {
        inFlight.delete(key);
      });
    inFlight.set(key, task);
    return task;
  }

  return { byId, seed, ensure, invalidate };
});
