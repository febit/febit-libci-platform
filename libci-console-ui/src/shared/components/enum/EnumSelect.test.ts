/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { EnumItem } from "@/domain/enums";
import { mount } from "@vue/test-utils";
import { describe, expect, it, vi } from "vitest";
import { defineComponent, h, ref } from "vue";

// NSelect teleports its dropdown to body, so selection is driven via the stub's update:value.
vi.mock("naive-ui", async importOriginal => {
  const { h } = await import("vue");
  const original = await importOriginal<typeof import("naive-ui")>();
  return {
    ...original,
    NSelect: {
      name: "NSelect",
      props: [
        "value",
        "options",
        "placeholder",
        "clearable",
        "filterable",
        "size",
        "multiple",
        "disabled",
        "renderLabel",
        "renderTag",
      ],
      // Emitted value per test: HIGH by default, overridable via data-emit.
      setup(props: Record<string, unknown>, { emit }: { emit: (e: string, v: unknown) => void }) {
        return () =>
          h("div", {
            "class": "stub-select",
            "data-value": JSON.stringify(props.value ?? null),
            "data-placeholder": String(props.placeholder ?? ""),
            "data-clearable": String(props.clearable ?? false),
            "data-filterable": String(props.filterable ?? false),
            "data-multiple": String(props.multiple ?? false),
            "data-disabled": String(props.disabled ?? false),
            "data-options": JSON.stringify((props.options as { value: string }[]).map(o => o.value)),
            "onclick": (e: MouseEvent) => {
              const raw = (e.currentTarget as HTMLElement).dataset.emit;
              emit("update:value", raw === undefined ? "HIGH" : JSON.parse(raw));
            },
          });
      },
    },
  };
});

vi.mock("@/shared/i18n", async () => {
  const { mockSharedI18n } = await import("@/test-utils/i18n");
  return mockSharedI18n();
});

const NUMERIC = {
  LOW: { value: 0, label: () => "Low" },
  HIGH: { value: 1, label: () => "High" },
} as unknown as Record<string, EnumItem>;

const PLAIN = {
  ONLINE: { label: () => "Online" },
  OFFLINE: { label: () => "Offline" },
} as unknown as Record<string, EnumItem>;

function mountSelect(options: Record<string, EnumItem>, props: Record<string, unknown> = {}) {
  return mount(EnumSelect, { props: { options, modelValue: null, ...props } as never });
}

const stubOf = (w: ReturnType<typeof mountSelect>) => w.find(".stub-select");
const valueAttr = (w: ReturnType<typeof mountSelect>) => JSON.parse(stubOf(w).attributes("data-value")!);

describe("shared/components/ui/EnumSelect（枚举下拉）", () => {
  describe("选项与默认属性", () => {
    it("选项以 key 为 value、label() 为文案", () => {
      const w = mountSelect(PLAIN);
      expect(JSON.parse(stubOf(w).attributes("data-options")!)).toEqual(["ONLINE", "OFFLINE"]);
    });

    it("默认可清空 + 可搜索", () => {
      const w = mountSelect(PLAIN);
      expect(stubOf(w).attributes("data-clearable")).toBe("true");
      expect(stubOf(w).attributes("data-filterable")).toBe("true");
    });

    it("未传 placeholder → 回落 i18n 默认占位", () => {
      expect(stubOf(mountSelect(PLAIN)).attributes("data-placeholder")).toBe("T:cmp.enumSelect.placeholder");
    });

    it("自定义 placeholder 优先", () => {
      expect(stubOf(mountSelect(PLAIN, { placeholder: "请选择" })).attributes("data-placeholder")).toBe("请选择");
    });

    it("multiple / disabled 透传", () => {
      const w = mountSelect(PLAIN, { multiple: true, disabled: true });
      expect(stubOf(w).attributes("data-multiple")).toBe("true");
      expect(stubOf(w).attributes("data-disabled")).toBe("true");
    });
  });

  describe("key ↔ 真实值转换（单选）", () => {
    it("key 型枚举：真实值即 key", () => {
      expect(valueAttr(mountSelect(PLAIN, { modelValue: "ONLINE" }))).toBe("ONLINE");
    });

    it("数值型枚举：真实值反查回 key 再交给 NSelect", () => {
      expect(valueAttr(mountSelect(NUMERIC, { modelValue: 1 }))).toBe("HIGH");
    });

    it("空值原样透传（null / undefined）", () => {
      expect(valueAttr(mountSelect(PLAIN, { modelValue: null }))).toBe(null);
      expect(valueAttr(mountSelect(PLAIN, { modelValue: undefined }))).toBe(null);
    });

    // Unconvertible values pass through as-is: never throw, never blank the dropdown.
    it("未知真实值原样传递（降级不崩）", () => {
      expect(valueAttr(mountSelect(PLAIN, { modelValue: "GHOST" }))).toBe("GHOST");
    });
  });

  // Write-back via a real parent + v-model: wrapper.emitted() is unavailable here.
  describe("回写（set 方向）", () => {
    /** Mount "host + v-model", trigger one selection, return the parent ref's final value. */
    function host(initial: unknown, emitValue: unknown, props: Record<string, unknown> = {}) {
      const picked = ref<unknown>(initial);
      const Host = defineComponent({
        setup() {
          return () =>
            h(EnumSelect, {
              "options": NUMERIC,
              ...props,
              "modelValue": picked.value as never,
              "onUpdate:modelValue": (v: unknown) => {
                picked.value = v;
              },
            });
        },
      });
      const w = mount(Host, { attrs: {} });
      w.find(".stub-select").element.setAttribute("data-emit", JSON.stringify(emitValue));
      return { picked, click: () => w.find(".stub-select").trigger("click") };
    }

    it("单选：key 转回真实值（数值型的关键契约）", async () => {
      const { picked, click } = host(0, "HIGH");
      await click();
      expect(picked.value).toBe(1);
    });

    it("多选：key 数组转回真实值数组", async () => {
      const { picked, click } = host([], ["HIGH"], { multiple: true });
      await click();
      expect(picked.value).toEqual([1]);
    });

    it("清空 → 回写 null（而非 undefined 或空串）", async () => {
      const { picked, click } = host(1, null);
      await click();
      expect(picked.value).toBe(null);
    });

    it("未知 key → 回落为该 key 字符串（不静默丢弃）", async () => {
      const { picked, click } = host(0, "GHOST");
      await click();
      expect(picked.value).toBe("GHOST");
    });
  });

  describe("多选转换", () => {
    it("真实值数组映射为 key 数组", () => {
      expect(valueAttr(mountSelect(NUMERIC, { multiple: true, modelValue: [0, 1] }))).toEqual(["LOW", "HIGH"]);
    });

    it("未选时为数组（null 不落到 NSelect）", () => {
      expect(valueAttr(mountSelect(PLAIN, { multiple: true, modelValue: null }))).toEqual([]);
      expect(valueAttr(mountSelect(PLAIN, { multiple: true, modelValue: undefined }))).toEqual([]);
    });
  });
});
