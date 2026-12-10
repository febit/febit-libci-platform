/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { defineStore } from "pinia";
import { computed, ref } from "vue";
import { logger } from "@/shared/utils/logger";
import { RealtimeError } from "./realtimeError";
import type { ConnectionStatus, EventHandler, RealtimeMessage } from "./realtimeTypes";
import { CLOSE_AUTH_FAILED, CLOSE_NORMAL, useRealtimeTransport } from "./realtimeTransport";

// Re-exported for consumers that still import these types from `@/stores/realtime` (e.g. runtime-state).
export type { EventHandler, RealtimeMessage } from "./realtimeTypes";

export interface SubscriptionEndpoints {
  subscribe: string;
  unsubscribe: string;
}

interface PendingSubscribe {
  endpoints: SubscriptionEndpoints;
  params: { pipelineIds: number[] };
  handler: EventHandler;
  resolve: (denied: number[]) => void;
  reject: (err: Error) => void;
}

interface ActiveEntry {
  endpoints: SubscriptionEndpoints;
  eventsMethod: string;
  params: Record<string, unknown>;
  /** Several consumers may subscribe to the exact same batch; each one must still receive its events. */
  handlers: Set<EventHandler>;
}

const NOTIFY_STATES = "/v1/notification/states";
export const NOTIFY_ERRORS = "/v1/notification/errors";

function subscriptionKey(subscribeMethod: string, params: Record<string, unknown>): string {
  return `${subscribeMethod}:${JSON.stringify(params)}`;
}

// Every tracked entry is a batch subscription keyed by pipelineIds; the backend emits node events under
// `${NOTIFY_STATES}/{pipeline|stage|job}`, so match on that prefix (trailing slash guards siblings like
// `/v1/notification/states-foo`) and the id set.
function eventMatchesSubscription(msg: RealtimeMessage, entry: ActiveEntry): boolean {
  if (msg.method == null || !msg.method.startsWith(`${entry.eventsMethod}/`)) {
    return false;
  }
  const msgParams = msg.params ?? {};
  const batchIds = entry.params.pipelineIds;
  if (!Array.isArray(batchIds)) {
    return false;
  }
  return typeof msgParams.pipelineId === "number" && batchIds.includes(msgParams.pipelineId);
}

export const useRealtimeStore = defineStore("realtime", () => {
  const transport = useRealtimeTransport();

  const subscriptions = ref<Map<string, ActiveEntry>>(new Map());
  const subscribedKeys = computed(() => [...subscriptions.value.keys()]);
  const pendingSubscribeQueue: PendingSubscribe[] = [];

  // The transport tracks the raw socket state; "active" (connected + has subscriptions) is layered on top here.
  const status = computed<ConnectionStatus>(() =>
    transport.status.value === "connected" && subscriptions.value.size > 0 ? "active" : transport.status.value,
  );

  function flushPendingQueue(): void {
    const queued = pendingSubscribeQueue.splice(0);
    for (const item of queued) {
      // Only batch subscriptions are queued; re-issue each now that the socket is open.
      void subscribeBatch(item.endpoints, item.params, item.handler).then(denied => item.resolve(denied), item.reject);
    }
  }

  async function subscribeBatch(
    endpoints: SubscriptionEndpoints,
    params: { pipelineIds: number[] },
    handler: EventHandler,
  ): Promise<number[]> {
    const eventsMethod = NOTIFY_STATES;
    // Sorted: the subscription key embeds the id list, and hold iteration order varies with mount ordering.
    const ids = [...new Set(params.pipelineIds)].sort((a, b) => a - b);
    if (ids.length === 0) {
      return [];
    }

    const batchParams = { pipelineIds: ids };
    const key = subscriptionKey(endpoints.subscribe, batchParams);
    const existing = subscriptions.value.get(key);
    if (existing) {
      // Same batch, another consumer: register its handler instead of dropping it.
      if (!existing.handlers.has(handler)) {
        existing.handlers.add(handler);
      }
      return [];
    }

    if (!transport.isConnected()) {
      return new Promise((resolve, reject) => {
        pendingSubscribeQueue.push({
          endpoints,
          params: batchParams,
          handler,
          resolve,
          reject,
        });
      });
    }

    const result = await transport.request(endpoints.subscribe, batchParams);
    subscriptions.value.set(key, {
      endpoints,
      eventsMethod,
      params: batchParams,
      handlers: new Set([handler]),
    });

    const deniedIds = (result as { denied?: unknown } | undefined)?.denied;
    if (!Array.isArray(deniedIds)) {
      return [];
    }
    return deniedIds.filter((id): id is number => typeof id === "number");
  }

  function unsubscribeBatch(endpoints: SubscriptionEndpoints, params: { pipelineIds: number[] }): void {
    const drop = new Set(params.pipelineIds);
    if (drop.size === 0) {
      return;
    }
    const matched: { key: string; entry: ActiveEntry; removed: number[]; keep: number[] }[] = [];
    for (const [key, entry] of subscriptions.value) {
      if (entry.endpoints.subscribe !== endpoints.subscribe || !Array.isArray(entry.params.pipelineIds)) {
        continue;
      }
      const ids = entry.params.pipelineIds as number[];
      const removed = ids.filter(id => drop.has(id));
      if (removed.length === 0) {
        continue;
      }
      matched.push({ key, entry, removed, keep: ids.filter(id => !drop.has(id)) });
    }
    // Queued intents (subscribed while offline) must be trimmed too, or the ids come back as ghost subscriptions.
    for (let i = pendingSubscribeQueue.length - 1; i >= 0; i--) {
      const item = pendingSubscribeQueue[i];
      if (!item) {
        continue;
      }
      const queued = item.params.pipelineIds;
      const keep = queued.filter(id => !drop.has(id));
      if (keep.length === queued.length) {
        continue;
      }
      if (keep.length === 0) {
        pendingSubscribeQueue.splice(i, 1);
        item.resolve([]);
      } else {
        item.params.pipelineIds = keep;
      }
    }
    if (matched.length === 0) {
      return;
    }
    for (const { key, entry, removed, keep } of matched) {
      transport.notify(entry.endpoints.unsubscribe, { pipelineIds: removed });
      subscriptions.value.delete(key);
      if (keep.length > 0) {
        const nextParams = { ...entry.params, pipelineIds: keep };
        subscriptions.value.set(subscriptionKey(endpoints.subscribe, nextParams), { ...entry, params: nextParams });
      }
    }
  }

  function dispatchNotification(method: string, params: unknown): void {
    if (method === NOTIFY_ERRORS) {
      logger.error("realtime", "Server reported a realtime error", { params });
      return;
    }
    const msg: RealtimeMessage = { method, params: params as Record<string, unknown> };
    for (const [, entry] of subscriptions.value) {
      if (!eventMatchesSubscription(msg, entry)) {
        continue;
      }
      for (const handler of entry.handlers) {
        try {
          handler(msg);
        } catch (err) {
          // One failing handler must not interrupt dispatch to the other subscriptions.
          logger.error(
            "realtime",
            "Subscription event handler threw",
            { method: entry.eventsMethod, params: entry.params },
            err,
          );
        }
      }
    }
  }

  async function resubscribeAll(): Promise<void> {
    // Re-subscribe every tracked entry after a reconnect, reusing its key so no subscription is lost.
    let failed = 0;
    for (const entry of subscriptions.value.values()) {
      try {
        await transport.request(entry.endpoints.subscribe, entry.params);
      } catch {
        failed++;
        logger.warn("realtime", "Failed to re-subscribe after reconnect", {
          method: entry.endpoints.subscribe,
          params: entry.params,
        });
      }
    }
    if (failed > 0) {
      // Entries are kept but the server does not know them: force a reconnect, whose handshake retries this loop.
      logger.warn("realtime", "Re-subscribe incomplete; reconnecting instead of reporting a healthy channel", {
        failed,
      });
      transport.closeWithGoingAway("resubscribe failed");
    }
  }

  function disconnect(): void {
    for (const [, entry] of subscriptions.value) {
      transport.notify(entry.endpoints.unsubscribe, entry.params);
    }
    subscriptions.value.clear();
    for (const { reject } of pendingSubscribeQueue) {
      reject(new RealtimeError(CLOSE_NORMAL, "connection closed by client"));
    }
    pendingSubscribeQueue.length = 0;
    transport.disconnect();
  }

  const reconnectListeners = new Set<() => void>();

  transport.onOpen(() => {
    void resubscribeAll();
    flushPendingQueue();
    for (const listener of reconnectListeners) {
      listener();
    }
  });
  transport.onNotification(dispatchNotification);
  transport.onAuthFailed(() => {
    for (const { reject } of pendingSubscribeQueue) {
      reject(new RealtimeError(CLOSE_AUTH_FAILED, "realtime authentication failed"));
    }
    pendingSubscribeQueue.length = 0;
  });

  return {
    status,
    isOnline: transport.isOnline,
    retryCount: transport.retryCount,
    error: transport.error,
    subscribedKeys,
    subscribeBatch,
    unsubscribeBatch,
    onReconnect: (cb: () => void) => {
      reconnectListeners.add(cb);
      return () => reconnectListeners.delete(cb);
    },
    connect: transport.connect,
    disconnect,
    reauthenticate: transport.reauthenticate,
  };
});
