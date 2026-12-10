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

describe("useLocalDraft（本地草稿）", () => {
  beforeEach(() => {
    stubLocalStorage();
  });

  it("save 后 load 能取回完全对齐的草稿", () => {
    const d = useLocalDraft<{ name: string }>({ featureKey: "wh", id: "1" });
    expect(d.has.value).toBe(false);
    d.save({ name: "x" });
    expect(d.has.value).toBe(true);
    expect(d.load()).toEqual({ name: "x" });
  });

  it("同 feature+id 覆盖写，仅保留一份（单草稿）", () => {
    const d = useLocalDraft<{ v: number }>({ featureKey: "wh", id: "1" });
    d.save({ v: 1 });
    d.save({ v: 2 });
    expect(d.load()).toEqual({ v: 2 });
  });

  it("不同 id 互不可见", () => {
    const a = useLocalDraft<{ v: number }>({ featureKey: "wh", id: "1" });
    const b = useLocalDraft<{ v: number }>({ featureKey: "wh", id: "2" });
    a.save({ v: 1 });
    expect(b.has.value).toBe(false);
    expect(b.load()).toBeNull();
  });

  it("不同表单互不覆盖（多标签页同时编辑不丢稿）", () => {
    const a = useLocalDraft<{ v: number }>({ featureKey: "wh", id: "1" });
    const b = useLocalDraft<{ v: number }>({ featureKey: "ci", id: "1" });
    a.save({ v: 1 });
    b.save({ v: 2 });
    expect(a.load()).toEqual({ v: 1 });
    expect(b.load()).toEqual({ v: 2 });
  });

  it("id 为响应式（computed / ref）时随变化重新对齐", () => {
    const id = ref("1");
    const d = useLocalDraft<{ v: number }>({ featureKey: "wh", id });
    d.save({ v: 1 });
    id.value = "2";
    expect(d.has.value).toBe(false);
    expect(d.load()).toBeNull();
  });

  it("computed featureKey / id 同样对齐", () => {
    const fk = computed(() => "wh");
    const d = useLocalDraft<{ v: number }>({ featureKey: fk, id: "1" });
    d.save({ v: 1 });
    expect(d.load()).toEqual({ v: 1 });
  });

  it("clear 后 has / load 消失", () => {
    const d = useLocalDraft<{ v: number }>({ featureKey: "wh", id: "1" });
    d.save({ v: 1 });
    d.clear();
    expect(d.has.value).toBe(false);
    expect(d.load()).toBeNull();
  });

  it("save 后 savedAt 为最近的毫秒时间戳", () => {
    const d = useLocalDraft<{ v: number }>({ featureKey: "wh", id: "1" });
    const before = Date.now();
    d.save({ v: 1 });
    const after = Date.now();
    expect(d.savedAt.value).toBeGreaterThanOrEqual(before);
    expect(d.savedAt.value).toBeLessThanOrEqual(after);
  });

  it("损坏的 JSON 不抛错，视为无草稿", () => {
    localStorage.setItem(draftStorageKey("wh", "1"), "{not json");
    const d = useLocalDraft<{ v: number }>({ featureKey: "wh", id: "1" });
    expect(d.has.value).toBe(false);
    expect(d.load()).toBeNull();
  });

  it("派生独立槽位：不同 id 的草稿互不串稿", () => {
    const a = useLocalDraft<{ v: number }>({ featureKey: "wh", id: "1" });
    const b = useLocalDraft<{ v: number }>({ featureKey: "wh", id: "2" });
    a.save({ v: 1 });
    expect(b.has.value).toBe(false);
    expect(b.load()).toBeNull();
  });

  it("自定义 storageKey 可隔离出独立的草稿槽", () => {
    const a = useLocalDraft<{ v: number }>({ featureKey: "wh", id: "1", storageKey: "slot-a" });
    const b = useLocalDraft<{ v: number }>({ featureKey: "wh", id: "1", storageKey: "slot-b" });
    a.save({ v: 1 });
    // Save and load must use the same slot: writing to the default key makes save succeed while load stays empty forever.
    expect(a.load()).toEqual({ v: 1 });
    expect(b.load()).toBeNull();
    expect(b.has.value).toBe(false);
  });

  it("过期的草稿视为无并懒清理", () => {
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

  it("clearAllDrafts 只清草稿前缀，保留其他本地数据", () => {
    const d = useLocalDraft<{ v: number }>({ featureKey: "wh", id: "1" });
    d.save({ v: 1 });
    localStorage.setItem("unrelated", "keep");

    clearAllDrafts();

    expect(d.load()).toBeNull();
    expect(localStorage.getItem("unrelated")).toBe("keep");
  });

  it("purgeExpiredDrafts 清理过期 / 损坏草稿", () => {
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

  it("purgeExpiredDrafts 超过软上限时按 savedAt 升序淘汰最旧", () => {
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
