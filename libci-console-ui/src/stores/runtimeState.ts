/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { JobStateVO, PipelineStateVO, StageStateVO } from "@/api/schema";
import type { PipelineStateCache, PipelineStateSnapshot } from "@/domain/realtime-state";
import {
  applyJobState,
  applyPipelineState,
  applyStageState,
  createPipelineStateCache,
  snapshotOfCache,
} from "@/domain/realtime-state";
import type { RealtimeMessage, SubscriptionEndpoints } from "@/stores/realtime";
import { useRealtimeStore } from "@/stores/realtime";
import { defineStore } from "pinia";
import { reactive } from "vue";
import { PipelinesApi } from "@/api/pipeline";
import { logger } from "@/shared/utils/logger";
import { useAuthStore } from "@/stores/auth";

const PIPELINE_ENDPOINTS: SubscriptionEndpoints = {
  subscribe: "/v1/state/subscribe/pipelines",
  unsubscribe: "/v1/state/unsubscribe/pipelines",
};

// Debounce merges subscribes/unsubscribes into one message.
const SYNC_DEBOUNCE_MS = 80;
// A failed batch subscribe is retried with backoff, not at debounce speed: 80ms forever would hammer the server.
const SYNC_RETRY_BASE_MS = 1000;
const SYNC_RETRY_MAX_MS = 30_000;
const SYNC_RETRY_MAX_ATTEMPTS = 5;

// Unheld snapshots are kept for back-navigation, so the map must stay bounded.
const MAX_IDLE_PIPELINE_CACHES = 50;

export const useRuntimeStateStore = defineStore("runtime-state", () => {
  const realtime = useRealtimeStore();
  const auth = useAuthStore();

  const pipelines = reactive(new Map<number, PipelineStateCache>());
  // Reference counting per hold generation: a release only removes its own generation, so a late release never kills newer holders.
  const holds = new Map<number, Set<number>>();
  let holdSeq = 0;
  const subscribed = new Set<number>();
  // Not counted as subscribed until the ack lands, and not re-issued meanwhile.
  const inFlight = new Set<number>();
  // Server-rejected ids: not retried.
  const denied = new Set<number>();

  let syncTimer: ReturnType<typeof setTimeout> | null = null;
  let ownerToken: string | null = null;
  let syncRetryAttempt = 0;

  // `realtime.disconnect()` clears its own subscriptions; this cache must move with the session too, or a new
  // account reuses the previous one's snapshots and believes the pipelines are already subscribed.
  function syncOwner(): void {
    if (ownerToken === auth.token) {
      return;
    }
    ownerToken = auth.token;
    if (syncTimer != null) {
      clearTimeout(syncTimer);
      syncTimer = null;
    }
    holds.clear();
    subscribed.clear();
    inFlight.clear();
    denied.clear();
    pipelines.clear();
    // A new account starts with a fresh retry budget; the old one's pending retries belong to the old session.
    syncRetryAttempt = 0;
  }

  function cacheFor(pipelineId: number): PipelineStateCache {
    let cache = pipelines.get(pipelineId);
    if (!cache) {
      cache = reactive(createPipelineStateCache(pipelineId));
      pipelines.set(pipelineId, cache);
      trimIdleCaches();
    }
    return cache;
  }

  // Eviction follows insertion order and never drops a held pipeline.
  function trimIdleCaches(): void {
    if (pipelines.size <= MAX_IDLE_PIPELINE_CACHES) {
      return;
    }
    for (const pipelineId of pipelines.keys()) {
      if (pipelines.size <= MAX_IDLE_PIPELINE_CACHES) {
        break;
      }
      if (!holds.has(pipelineId)) {
        pipelines.delete(pipelineId);
      }
    }
  }

  function snapshotOf(pipelineId: number): PipelineStateSnapshot | undefined {
    syncOwner();
    const cache = pipelines.get(pipelineId);
    return cache ? snapshotOfCache(cache) : undefined;
  }

  function dispatchNodeEvent(msg: RealtimeMessage): void {
    const ev = msg.params as Record<string, unknown> | undefined;
    if (!ev || typeof ev.pipelineId !== "number" || typeof ev.revision !== "number") {
      return;
    }
    const pipelineId = ev.pipelineId;
    const revision = ev.revision;
    const node = msg.method.slice(msg.method.lastIndexOf("/") + 1);
    // Adding a node kind is one edit here; unknown kinds are warned about, not silently dropped.
    const handlers: Record<string, (payload: Record<string, unknown>) => void> = {
      pipeline: payload => applyPipelineState(cacheFor(pipelineId), revision, payload as unknown as PipelineStateVO),
      stage: payload => {
        if (typeof payload.iid !== "number") {
          return;
        }
        applyStageState(cacheFor(pipelineId), payload.iid, revision, payload as unknown as StageStateVO);
      },
      job: payload => {
        if (typeof payload.iid !== "number") {
          return;
        }
        applyJobState(cacheFor(pipelineId), payload.iid, revision, payload as unknown as JobStateVO);
      },
    };
    const handler = Object.hasOwn(handlers, node) ? handlers[node] : undefined;
    if (!handler) {
      logger.warn("runtime-state", "Ignoring realtime event for unsupported node type", {
        method: msg.method,
        node,
        handled: Object.keys(handlers),
      });
      return;
    }
    handler(ev);
  }

  async function seed(pipelineId: number): Promise<void> {
    syncOwner();
    // An initialized cache must not be refetched: it would overwrite live data.
    if (pipelines.get(pipelineId)?.pipeline) {
      return;
    }
    const owner = ownerToken;
    try {
      const vo = await PipelinesApi.state({ id: pipelineId });
      // A session switch while the request was in flight invalidates this snapshot.
      if (ownerToken !== owner) {
        return;
      }
      applySeed(pipelineId, vo);
    } catch (err) {
      // Keep the existing cache and subscriptions instead of unsubscribing as if the list were empty.
      logger.warn("runtime-state", "State initialization failed", { pipelineId }, err);
    }
  }

  // A reconnect only re-subscribes; events emitted while the socket was down are never replayed, so the
  // cached state would stay stale forever if no later event arrives. Refetch held pipelines to fill the gap.
  // applySeed's per-node revision guard keeps an older REST snapshot from overwriting newer live events.
  async function refreshHeldAfterReconnect(): Promise<void> {
    syncOwner();
    const owner = ownerToken;
    const ids = [...holds.keys()].filter(isWanted);
    for (const pipelineId of ids) {
      try {
        const vo = await PipelinesApi.state({ id: pipelineId });
        if (ownerToken !== owner) {
          return;
        }
        applySeed(pipelineId, vo);
      } catch (err) {
        // Keep the stale cache: the next reconnect or hold retries; unsubscribing would be wrong here.
        logger.warn("runtime-state", "Reconnect state refresh failed", { pipelineId }, err);
      }
    }
  }

  realtime.onReconnect(() => {
    void refreshHeldAfterReconnect();
  });

  function applySeed(pipelineId: number, vo: PipelineStateVO): void {
    const cache = cacheFor(pipelineId);
    applyPipelineState(cache, vo.revision ?? 0, {
      pipelineId: vo.pipelineId,
      status: vo.status,
      revision: vo.revision,
      startedAt: vo.startedAt,
      completedAt: vo.completedAt,
    });
    for (const s of vo.stages ?? []) {
      if (s.iid == null) {
        continue;
      }
      applyStageState(cache, s.iid, s.revision ?? 0, s);
    }
    for (const j of vo.jobs ?? []) {
      if (j.iid == null) {
        continue;
      }
      applyJobState(cache, j.iid, j.revision ?? 0, j);
    }
  }

  function isWanted(pipelineId: number): boolean {
    const held = holds.get(pipelineId);
    return !!held && held.size > 0 && !denied.has(pipelineId);
  }

  function holdPipeline(pipelineId: number): () => void {
    syncOwner();
    let held = holds.get(pipelineId);
    if (!held) {
      held = new Set();
      holds.set(pipelineId, held);
    }
    if (held.size === 0) {
      denied.delete(pipelineId);
      void seed(pipelineId);
      scheduleSync();
    }
    const hold = ++holdSeq;
    held.add(hold);
    // Bound the release to this generation: duplicate and cross-generation releases are no-ops.
    return () => release(pipelineId, hold);
  }

  function release(pipelineId: number, hold: number): void {
    const held = holds.get(pipelineId);
    if (!held || !held.delete(hold)) {
      return;
    }
    if (held.size > 0) {
      return;
    }
    holds.delete(pipelineId);
    scheduleSync();
  }

  function scheduleSync(retry = false): void {
    // A fresh intent (hold/release) resets the budget; only the failure path passes `retry`.
    if (!retry) {
      syncRetryAttempt = 0;
    }
    if (syncTimer != null) {
      clearTimeout(syncTimer);
    }
    const delay = retry
      ? Math.min(SYNC_RETRY_BASE_MS * 2 ** (syncRetryAttempt - 1), SYNC_RETRY_MAX_MS)
      : SYNC_DEBOUNCE_MS;
    syncTimer = setTimeout(() => {
      syncTimer = null;
      syncSubscriptions();
    }, delay);
  }

  function syncSubscriptions(): void {
    const wanted = new Set<number>();
    for (const pipelineId of holds.keys()) {
      if (isWanted(pipelineId)) {
        wanted.add(pipelineId);
      }
    }

    const removed = [...subscribed].filter(pipelineId => !wanted.has(pipelineId));
    for (const pipelineId of removed) {
      subscribed.delete(pipelineId);
    }
    if (removed.length > 0) {
      // Unsubscribe per id: the released batch need not match the subscribed one.
      realtime.unsubscribeBatch(PIPELINE_ENDPOINTS, { pipelineIds: removed });
    }

    // Skip in-flight ids: not re-issued until the ack lands; the next debounce retries the intent.
    const added = [...wanted].filter(pipelineId => !subscribed.has(pipelineId) && !inFlight.has(pipelineId));
    if (added.length === 0) {
      return;
    }
    for (const pipelineId of added) {
      inFlight.add(pipelineId);
    }
    const owner = ownerToken;
    void realtime
      .subscribeBatch(PIPELINE_ENDPOINTS, { pipelineIds: added }, dispatchNodeEvent)
      .then(deniedIds => {
        // A session switch cleared the caches: this ack belongs to the previous owner.
        if (ownerToken !== owner) {
          return;
        }
        syncRetryAttempt = 0;
        const rejected = new Set(deniedIds);
        for (const pipelineId of added) {
          inFlight.delete(pipelineId);
          if (rejected.has(pipelineId)) {
            denied.add(pipelineId);
            continue;
          }
          subscribed.add(pipelineId);
        }
        // Released while the ack was in flight: an extra unsubscribe must follow or they stay as ghost subscriptions.
        const stale = added.filter(pipelineId => !denied.has(pipelineId) && !isWanted(pipelineId));
        if (stale.length === 0) {
          return;
        }
        for (const pipelineId of stale) {
          subscribed.delete(pipelineId);
        }
        logger.info("runtime-state", "Subscribe ack arrived after unsubscribe; re-sending the unsubscribe", {
          pipelineIds: stale,
        });
        realtime.unsubscribeBatch(PIPELINE_ENDPOINTS, { pipelineIds: stale });
      })
      .catch(err => {
        if (ownerToken !== owner) {
          return;
        }
        for (const pipelineId of added) {
          inFlight.delete(pipelineId);
        }
        const status = (err as { httpStatus?: number })?.httpStatus;
        if (status === 401 || status === 403) {
          // Access denied will not change on retry: mark the ids so the next sync does not re-issue them.
          for (const pipelineId of added) {
            denied.add(pipelineId);
          }
          logger.warn("runtime-state", "Batch subscribe denied; not retrying", err);
          return;
        }
        syncRetryAttempt += 1;
        if (syncRetryAttempt > SYNC_RETRY_MAX_ATTEMPTS) {
          logger.warn("runtime-state", "Batch subscribe failed repeatedly; giving up until the next hold change", err);
          return;
        }
        logger.warn("runtime-state", "Batch subscribe failed, retrying with backoff", err);
        scheduleSync(true);
      });
  }

  return {
    snapshotOf,
    holdPipeline,
  };
});
