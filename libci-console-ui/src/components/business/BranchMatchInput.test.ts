/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { VueWrapper } from "@vue/test-utils";
import { mount } from "@vue/test-utils";
import { describe, expect, it, vi } from "vitest";
import { defineComponent, h, ref } from "vue";

// Keeps the other exports: dropping them breaks the shared i18n instance.
vi.mock("vue-i18n", async importOriginal => ({
  ...(await importOriginal<typeof import("vue-i18n")>()),
  useI18n: () => ({ t: (key: string) => `T:${key}` }),
}));

interface Rule {
  pattern: string;
  matchType: string;
}

function host(initial: Rule[], extra: Record<string, unknown> = {}) {
  const picked = ref<Rule[]>(initial);
  const Host = defineComponent({
    setup() {
      return () =>
        h(BranchMatchInput, {
          ...extra,
          "modelValue": picked.value as never,
          "onUpdate:modelValue": (v: Rule[]) => {
            picked.value = v;
          },
        });
    },
  });
  const w = mount(Host);
  return { w, picked };
}

function buttons(w: VueWrapper): VueWrapper[] {
  return w.findAll("button.n-button") as unknown as VueWrapper[];
}

function addButton(w: VueWrapper): VueWrapper {
  const btn = buttons(w).find(b => b.text().includes("T:base.action.add.label"));
  if (!btn) {
    throw new Error("未找到新增按钮");
  }
  return btn;
}

function deleteButtons(w: VueWrapper): VueWrapper[] {
  return w.findAll('button[aria-label="T:base.action.delete.label"]') as unknown as VueWrapper[];
}

describe("components/business/BranchMatchInput（分支匹配规则）", () => {
  it("每条规则渲染一行，行数随 modelValue 变化", () => {
    expect(host([{ pattern: "main", matchType: "EXACT" }]).w.findAll(".libci-branch-match__row")).toHaveLength(1);
    expect(
      host([
        { pattern: "a", matchType: "EXACT" },
        { pattern: "b", matchType: "GLOB" },
      ]).w.findAll(".libci-branch-match__row"),
    ).toHaveLength(2);
  });

  it("新增：追加一条默认规则（pattern 空 + EXACT），不修改原数组", async () => {
    const initial: Rule[] = [{ pattern: "main", matchType: "EXACT" }];
    const { w, picked } = host(initial);

    await addButton(w).trigger("click");

    expect(picked.value).toEqual([
      { pattern: "main", matchType: "EXACT" },
      { pattern: "", matchType: "EXACT" },
    ]);
    expect(initial).toHaveLength(1);
  });

  it("删除：移除对应索引，保留其余顺序", async () => {
    const { w, picked } = host([
      { pattern: "a", matchType: "EXACT" },
      { pattern: "b", matchType: "GLOB" },
      { pattern: "c", matchType: "REGEX" },
    ]);

    const dels = deleteButtons(w);
    expect(dels).toHaveLength(3);
    await dels[1]!.trigger("click");

    expect(picked.value).toEqual([
      { pattern: "a", matchType: "EXACT" },
      { pattern: "c", matchType: "REGEX" },
    ]);
  });

  it("disabled：新增与删除按钮均置灰", () => {
    const { w } = host([{ pattern: "main", matchType: "EXACT" }], { disabled: true });

    expect((addButton(w).element as HTMLButtonElement).disabled).toBe(true);
    expect((deleteButtons(w)[0]!.element as HTMLButtonElement).disabled).toBe(true);
  });
});
