/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { ComputedRef, MaybeRefOrGetter } from "vue";
import { computed, getCurrentScope, ref, toValue } from "vue";
import { logger } from "@/shared/utils/logger";

const DRAFT_PREFIX = "libci:draft:v1";

export function draftStorageKey(featureKey: string, id: string): string {
  return `${DRAFT_PREFIX}:${featureKey}:${id}`;
}

export const DRAFT_TTL_MS = 2 * 24 * 60 * 60 * 1000;
export const DRAFT_MAX_COUNT = 16;

function isExpired(savedAt: number | undefined, now: number): boolean {
  return typeof savedAt !== "number" || now - savedAt > DRAFT_TTL_MS;
}

export function purgeExpiredDrafts(now: number = Date.now()): void {
  if (typeof localStorage === "undefined") {
    return;
  }
  const prefix = `${DRAFT_PREFIX}:`;
  const expired: string[] = [];
  const alive: { key: string; savedAt: number }[] = [];
  for (let i = 0; i < localStorage.length; i++) {
    const key = localStorage.key(i);
    if (!key || !key.startsWith(prefix)) {
      continue;
    }
    const raw = localStorage.getItem(key);
    if (!raw) {
      continue;
    }
    try {
      const env = JSON.parse(raw) as DraftEnvelope<unknown>;
      if (isExpired(env.savedAt, now)) {
        expired.push(key);
      } else {
        alive.push({ key, savedAt: env.savedAt });
      }
    } catch (e) {
      logger.warn("draft", "Discarded unparsable draft", { key }, e);
      expired.push(key);
    }
  }
  for (const key of expired) {
    try {
      localStorage.removeItem(key);
    } catch (e) {
      logger.warn("draft", "Failed to remove expired draft", { key }, e);
    }
  }
  if (alive.length > DRAFT_MAX_COUNT) {
    alive.sort((a, b) => a.savedAt - b.savedAt);
    for (const { key } of alive.slice(0, alive.length - DRAFT_MAX_COUNT)) {
      try {
        localStorage.removeItem(key);
      } catch (e) {
        logger.warn("draft", "Failed to remove overflow draft", { key }, e);
      }
    }
  }
}

export function clearAllDrafts(): void {
  if (typeof localStorage === "undefined") {
    return;
  }
  const prefix = `${DRAFT_PREFIX}:`;
  const keys: string[] = [];
  for (let i = 0; i < localStorage.length; i++) {
    const key = localStorage.key(i);
    if (key && key.startsWith(prefix)) {
      keys.push(key);
    }
  }
  for (const key of keys) {
    try {
      localStorage.removeItem(key);
    } catch (e) {
      logger.warn("draft", "Failed to clear draft", { key }, e);
    }
  }
}

interface DraftEnvelope<T> {
  featureKey: string;
  id: string;
  savedAt: number;
  data: T;
}

export interface UseLocalDraftOptions {
  featureKey: MaybeRefOrGetter<string>;
  id: MaybeRefOrGetter<string>;
  storageKey?: MaybeRefOrGetter<string>;
}

export interface LocalDraft<T> {
  has: ComputedRef<boolean>;
  savedAt: ComputedRef<number | null>;
  id: ComputedRef<string>;
  load: () => T | null;
  save: (data: T, idOverride?: string) => void;
  clear: () => void;
}

export function useLocalDraft<T = unknown>(opts: UseLocalDraftOptions): LocalDraft<T> {
  const currentId = computed(() => toValue(opts.id));
  const currentKey = computed(() => {
    const custom = toValue(opts.storageKey);
    return custom != null && custom !== "" ? custom : draftStorageKey(toValue(opts.featureKey), currentId.value);
  });
  const revision = ref(0);

  // Cross-tab sync only: a setItem in this tab fires no storage event, so there is no double bump.
  // Without a scope there is nothing to dispose the listener with, so skip it rather than leak forever.
  if (typeof window !== "undefined" && getCurrentScope()) {
    const onStorage = (e: StorageEvent) => {
      if (e.key === currentKey.value || e.key === null) {
        revision.value++;
      }
    };
    window.addEventListener("storage", onStorage);
    onScopeDispose(() => window.removeEventListener("storage", onStorage));
  }

  function read(): DraftEnvelope<T> | null {
    if (typeof localStorage === "undefined") {
      return null;
    }
    const raw = localStorage.getItem(currentKey.value);
    logger.debug("draft:local", "read", { key: currentKey.value, hasRaw: !!raw });
    if (!raw) {
      return null;
    }
    try {
      const parsed = JSON.parse(raw) as DraftEnvelope<T>;
      // Guards a custom shared storageKey: another form's draft must not load here.
      if (parsed.featureKey !== toValue(opts.featureKey) || parsed.id !== toValue(opts.id)) {
        return null;
      }
      // Pruning is a write side effect here, but never bump revision inside it: that re-triggers the getter.
      if (isExpired(parsed.savedAt, Date.now())) {
        try {
          localStorage.removeItem(currentKey.value);
        } catch (e) {
          logger.warn("draft", "Failed to remove expired draft", { key: currentKey.value }, e);
        }
        return null;
      }
      return parsed;
    } catch (e) {
      logger.warn("draft", "Discarded unparsable draft", { key: currentKey.value }, e);
      return null;
    }
  }

  const has = computed(() => {
    void revision.value;
    return read() !== null;
  });

  const savedAt = computed(() => {
    void revision.value;
    return read()?.savedAt ?? null;
  });

  function load(): T | null {
    return read()?.data ?? null;
  }

  function save(data: T, idOverride?: string): void {
    if (typeof localStorage === "undefined") {
      return;
    }
    const id = idOverride ?? currentId.value;
    // A pinned id (edit captured before an entity switch) needs its own slot; the current id must keep the configured
    // key, or a custom `storageKey` would save where `load` never reads.
    const slot = id !== currentId.value ? draftStorageKey(toValue(opts.featureKey), id) : currentKey.value;
    logger.debug("draft:local", "save", {
      key: slot,
      featureKey: toValue(opts.featureKey),
      id,
    });
    const envelope: DraftEnvelope<T> = {
      featureKey: toValue(opts.featureKey),
      id,
      savedAt: Date.now(),
      data,
    };
    try {
      localStorage.setItem(slot, JSON.stringify(envelope));
      revision.value++;
    } catch (e) {
      // A draft failure (quota exceeded / private mode) must never block form operations.
      logger.warn("draft", "Failed to save draft", { key: slot }, e);
    }
  }

  function clear(): void {
    if (typeof localStorage === "undefined") {
      return;
    }
    try {
      localStorage.removeItem(currentKey.value);
      revision.value++;
    } catch (e) {
      logger.warn("draft", "Failed to clear draft", { key: currentKey.value }, e);
    }
  }

  return { has, savedAt, id: currentId, load, save, clear };
}
