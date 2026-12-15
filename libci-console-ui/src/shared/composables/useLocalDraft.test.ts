/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { beforeEach, describe, expect, it } from "vitest";
import { computed } from "vue";
import { stubLocalStorage } from "@/test/localStorage";
import {
  clearAllDrafts,
  DRAFT_MAX_COUNT,
  DRAFT_TTL_MS,
  draftStorageKey,
  purgeExpiredDrafts,
  useLocalDraft,
} from "./useLocalDraft";

describe("useLocalDraft (local drafts)", () => {
  beforeEach(() => {
    stubLocalStorage();
  });

  it("load retrieves the exact saved draft", () => {
    const d = useLocalDraft<{ name: string }>({ featureKey: "wh", id: "1" });
    expect(d.has.value).toBe(false);
    d.save({ name: "x" });
    expect(d.has.value).toBe(true);
    expect(d.load()).toEqual({ name: "x" });
  });

  it("same feature+id overwrites, keeps only one (single draft)", () => {
    const d = useLocalDraft<{ v: number }>({ featureKey: "wh", id: "1" });
    d.save({ v: 1 });
    d.save({ v: 2 });
    expect(d.load()).toEqual({ v: 2 });
  });

  it("different ids are invisible to each other", () => {
    const a = useLocalDraft<{ v: number }>({ featureKey: "wh", id: "1" });
    const b = useLocalDraft<{ v: number }>({ featureKey: "wh", id: "2" });
    a.save({ v: 1 });
    expect(b.has.value).toBe(false);
    expect(b.load()).toBeNull();
  });

  it("different forms do not overwrite each other (concurrent tabs keep drafts)", () => {
    const a = useLocalDraft<{ v: number }>({ featureKey: "wh", id: "1" });
    const b = useLocalDraft<{ v: number }>({ featureKey: "ci", id: "1" });
    a.save({ v: 1 });
    b.save({ v: 2 });
    expect(a.load()).toEqual({ v: 1 });
    expect(b.load()).toEqual({ v: 2 });
  });

  it("reactive id (computed / ref) realigns on change", () => {
    const id = ref("1");
    const d = useLocalDraft<{ v: number }>({ featureKey: "wh", id });
    d.save({ v: 1 });
    id.value = "2";
    expect(d.has.value).toBe(false);
    expect(d.load()).toBeNull();
  });

  it("computed featureKey / id also realign", () => {
    const fk = computed(() => "wh");
    const d = useLocalDraft<{ v: number }>({ featureKey: fk, id: "1" });
    d.save({ v: 1 });
    expect(d.load()).toEqual({ v: 1 });
  });

  it("clear removes the draft from has / load", () => {
    const d = useLocalDraft<{ v: number }>({ featureKey: "wh", id: "1" });
    d.save({ v: 1 });
    d.clear();
    expect(d.has.value).toBe(false);
    expect(d.load()).toBeNull();
  });

  it("savedAt is the latest millisecond timestamp after save", () => {
    const d = useLocalDraft<{ v: number }>({ featureKey: "wh", id: "1" });
    const before = Date.now();
    d.save({ v: 1 });
    const after = Date.now();
    expect(d.savedAt.value).toBeGreaterThanOrEqual(before);
    expect(d.savedAt.value).toBeLessThanOrEqual(after);
  });

  it("corrupt JSON does not throw, treated as no draft", () => {
    localStorage.setItem(draftStorageKey("wh", "1"), "{not json");
    const d = useLocalDraft<{ v: number }>({ featureKey: "wh", id: "1" });
    expect(d.has.value).toBe(false);
    expect(d.load()).toBeNull();
  });

  it("derived independent slots: drafts of different ids stay separate", () => {
    const a = useLocalDraft<{ v: number }>({ featureKey: "wh", id: "1" });
    const b = useLocalDraft<{ v: number }>({ featureKey: "wh", id: "2" });
    a.save({ v: 1 });
    expect(b.has.value).toBe(false);
    expect(b.load()).toBeNull();
  });

  it("custom storageKey isolates an independent draft slot", () => {
    const a = useLocalDraft<{ v: number }>({ featureKey: "wh", id: "1", storageKey: "slot-a" });
    const b = useLocalDraft<{ v: number }>({ featureKey: "wh", id: "1", storageKey: "slot-b" });
    a.save({ v: 1 });
    // Save and load must use the same slot: writing to the default key makes save succeed while load stays empty forever.
    expect(a.load()).toEqual({ v: 1 });
    expect(b.load()).toBeNull();
    expect(b.has.value).toBe(false);
  });

  it("expired drafts are treated as absent and lazily cleaned", () => {
    const key = draftStorageKey("wh", "1");
    localStorage.setItem(
      key,
      JSON.stringify({ featureKey: "wh", id: "1", savedAt: Date.now() - DRAFT_TTL_MS - 1000, data: { v: 1 } }),
    );
    const d = useLocalDraft<{ v: number }>({ featureKey: "wh", id: "1" });
    expect(d.has.value).toBe(false);
    expect(d.load()).toBeNull();
    expect(localStorage.getItem(key)).toBeNull();
  });

  it("clearAllDrafts only clears the draft prefix, keeps other local data", () => {
    const d = useLocalDraft<{ v: number }>({ featureKey: "wh", id: "1" });
    d.save({ v: 1 });
    localStorage.setItem("unrelated", "keep");

    clearAllDrafts();

    expect(d.load()).toBeNull();
    expect(localStorage.getItem("unrelated")).toBe("keep");
  });

  it("purgeExpiredDrafts removes expired / corrupt drafts", () => {
    const now = 1_000_000_000_000;
    const write = (fk: string, id: string, savedAt: number) =>
      localStorage.setItem(draftStorageKey(fk, id), JSON.stringify({ featureKey: fk, id, savedAt, data: 1 }));
    write("a", "1", now - DRAFT_TTL_MS - 1);
    write("b", "1", now);
    write("c", "1", now - 1000);
    localStorage.setItem(draftStorageKey("d", "1"), "{bad json");
    purgeExpiredDrafts(now);
    expect(localStorage.getItem(draftStorageKey("a", "1"))).toBeNull();
    expect(localStorage.getItem(draftStorageKey("d", "1"))).toBeNull();
    expect(localStorage.getItem(draftStorageKey("b", "1"))).not.toBeNull();
    expect(localStorage.getItem(draftStorageKey("c", "1"))).not.toBeNull();
  });

  it("purgeExpiredDrafts evicts oldest by savedAt ascending over soft limit", () => {
    const now = 3_000_000_000_000;
    const total = DRAFT_MAX_COUNT + 5;
    for (let i = 0; i < total; i++) {
      localStorage.setItem(
        draftStorageKey("f", String(i)),
        JSON.stringify({ featureKey: "f", id: String(i), savedAt: now - (total - 1 - i) * 1000, data: i }),
      );
    }
    purgeExpiredDrafts(now);
    for (let i = 0; i < 5; i++) {
      expect(localStorage.getItem(draftStorageKey("f", String(i)))).toBeNull();
    }
    for (let i = 5; i < total; i++) {
      expect(localStorage.getItem(draftStorageKey("f", String(i)))).not.toBeNull();
    }
    expect(localStorage.length).toBe(DRAFT_MAX_COUNT);
  });
});
