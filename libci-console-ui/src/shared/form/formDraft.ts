/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { Ref } from "vue";
import { getCurrentScope, onScopeDispose, ref, toValue, watch } from "vue";
import { useDebounceFn } from "@vueuse/core";
import { useLocalDraft } from "@/shared/composables/useLocalDraft";
import { logger } from "@/shared/utils/logger";
import { clone, deepEqual, setAtPath, valueAtPath } from "./equality";
import { createLoadSettle } from "./loadSettle";

function collectLeafPaths(root: unknown, prefix: string, out: string[]): void {
  if (root == null || typeof root !== "object" || Array.isArray(root)) {
    out.push(prefix);
    return;
  }
  for (const [key, value] of Object.entries(root)) {
    const path = prefix ? `${prefix}.${key}` : key;
    if (value != null && typeof value === "object" && !Array.isArray(value)) {
      collectLeafPaths(value, path, out);
    } else {
      out.push(path);
    }
  }
}

export interface FormModelDraftOptions {
  featureKey: string | (() => string);
  id: string | (() => string);
  editable?: () => boolean;
  /** Dot paths supported for nested fields, e.g. "config.oauth.clientSecret". */
  sensitiveKeys?: readonly string[];
}

export interface FormDraft<T> {
  readonly status: Ref<"PENDING" | "DETECTING" | "DETECTED" | "COMMITTING" | "COMMITTED">;
  readonly present: Ref<boolean>;
  readonly savedAt: Ref<number | null>;
  readonly baseline: T;
  apply: (values: T) => void;
  peek: () => T | null;
  commit: () => void;
}

export interface DraftDeps<T> {
  form: Ref<T>;
  isDirty: () => boolean;
  readBaseline: () => T;
  rebase: (values: T) => void;
  markClean: () => void;
  loadValues: (values: T) => void;
  makeInitialDefault: () => T;
}

export interface DraftBinding<T> {
  readonly handle: FormDraft<T> | undefined;
  settle: () => void;
  invalidate: () => void;
  detect: (resnap: boolean) => void;
}

const SAVE_DEBOUNCE_MS = 500;
const SAVE_MAX_WAIT_MS = 4000;
const NOOP = (): void => {};

function noDraft<T>(): DraftBinding<T> {
  return {
    handle: undefined,
    settle: NOOP,
    invalidate: NOOP,
    detect: NOOP,
  };
}

export function createDraftBinding<T extends object>(
  options: FormModelDraftOptions | undefined,
  deps: DraftDeps<T>,
): DraftBinding<T> {
  if (!options) {
    return noDraft();
  }
  const opts = options;
  const { form } = deps;
  const local = useLocalDraft<T>({ featureKey: opts.featureKey, id: opts.id });

  function sanitized(): T {
    const data = clone(form.value);
    const keys = opts.sensitiveKeys ?? [];
    if (keys.length === 0) {
      return data;
    }
    const defaults = deps.makeInitialDefault() as Record<string, unknown>;
    const target = data as Record<string, unknown>;
    for (const key of keys) {
      setAtPath(target, key, valueAtPath(defaults, key));
    }
    return data;
  }

  const draftStatus = ref<"PENDING" | "DETECTING" | "DETECTED" | "COMMITTING" | "COMMITTED">("PENDING");
  const present = ref(false);
  // A single monotonic clock: loads and user writes advance it, apply does not.
  let revision = 0;
  // Pinned to the captured entity id, so a switched entity's slot never receives this write.
  let pendingWrite: { id: string; data: T } | null = null;

  // Load-phase settle: rebase absorbs the derived rewrites instead of reporting them as user edits.
  const loadSettle = createLoadSettle(() => deps.rebase(form.value));

  function isEditable(): boolean {
    return opts.editable == null || toValue(opts.editable) !== false;
  }

  const debouncedWrite = useDebounceFn(
    () => {
      const write = pendingWrite;
      pendingWrite = null;
      if (write != null && draftStatus.value === "COMMITTED" && deps.isDirty() && isEditable()) {
        local.save(write.data, write.id);
      }
    },
    SAVE_DEBOUNCE_MS,
    { maxWait: SAVE_MAX_WAIT_MS },
  );

  function scheduleAutosave(): void {
    if (draftStatus.value !== "COMMITTED" || !deps.isDirty() || !isEditable()) {
      pendingWrite = null;
      return;
    }
    pendingWrite = { id: local.id.value, data: sanitized() };
    debouncedWrite();
  }

  // Flush the in-flight edit before a load, writing with the captured id to keep it out of the wrong slot.
  function settle(): void {
    if (draftStatus.value === "COMMITTED" && deps.isDirty() && isEditable() && pendingWrite != null) {
      local.save(pendingWrite.data, pendingWrite.id);
    }
    pendingWrite = null;
    debouncedWrite.cancel();
  }

  // Durability: when the page is being unloaded, flush the in-flight edit immediately instead of
  // waiting out the autosave debounce (whose tail would otherwise be lost on close). This is a
  // storage-persistence concern, not a domain "session-end" event.
  if (typeof window !== "undefined") {
    const flushOnPageHide = (): void => settle();
    window.addEventListener("pagehide", flushOnPageHide);
    if (getCurrentScope()) {
      onScopeDispose(() => window.removeEventListener("pagehide", flushOnPageHide));
    }
  }

  function detect(resnap: boolean): void {
    const at = revision;
    draftStatus.value = "DETECTING";
    loadSettle.schedule(resnap, () => {
      // A user write before settle makes this detection stale.
      if (at !== revision) {
        return;
      }
      const stored = local.load();
      if (stored == null || deepEqual(stored, deps.readBaseline())) {
        if (stored != null) {
          local.clear();
        }
        draftStatus.value = "COMMITTED";
        present.value = false;
        return;
      }
      draftStatus.value = "DETECTED";
      present.value = true;
    });
  }

  const logUserEdit = useDebounceFn(() => {
    const sensitive = new Set<string>(opts.sensitiveKeys ?? []);
    const paths: string[] = [];
    collectLeafPaths(form.value, "", paths);
    const baseline = deps.readBaseline();
    const changed = paths
      .filter(path => !sensitive.has(path))
      .filter(path => !deepEqual(valueAtPath(form.value, path), valueAtPath(baseline, path)))
      .map(
        path =>
          `${path}: ${JSON.stringify(valueAtPath(baseline, path))} → ${JSON.stringify(valueAtPath(form.value, path))}`,
      )
      .join(" | ");
    logger.debug("draft:local", "user-edit", { changed, status: draftStatus.value });
  }, SAVE_DEBOUNCE_MS);

  watch(
    form,
    () => {
      if (loadSettle.active) {
        loadSettle.arm();
        return;
      }
      // Normalization is not an edit: fold it into the baseline, or autosave fires by mistake.
      if (deepEqual(form.value, deps.readBaseline())) {
        deps.rebase(form.value);
        return;
      }
      void logUserEdit();
      revision++;
      if (draftStatus.value === "DETECTED" || draftStatus.value === "DETECTING") {
        draftStatus.value = "COMMITTED";
        present.value = false;
      }
      scheduleAutosave();
    },
    { deep: true },
  );

  function applyDraft(values: T): void {
    // A snapshot captured before the apply carries superseded values: it must never land after them.
    pendingWrite = null;
    debouncedWrite.cancel();
    deps.loadValues(values);
    loadSettle.schedule(true);
  }

  function commitDraft(): void {
    local.clear();
    pendingWrite = null;
    debouncedWrite.cancel();
    deps.markClean();
    present.value = false;
    draftStatus.value = "COMMITTED";
  }

  return {
    handle: {
      status: draftStatus,
      present,
      savedAt: local.savedAt,
      get baseline() {
        return deps.readBaseline();
      },
      apply: applyDraft,
      peek: () => local.load(),
      commit: commitDraft,
    },
    settle,
    invalidate: () => {
      revision++;
    },
    detect,
  };
}
