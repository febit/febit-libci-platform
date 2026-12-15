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

describe("shared/components/ui/EnumSelect (enum select)", () => {
  describe("options and default props", () => {
    it("options use key as value, label() as text", () => {
      const w = mountSelect(PLAIN);
      expect(JSON.parse(stubOf(w).attributes("data-options")!)).toEqual(["ONLINE", "OFFLINE"]);
    });

    it("clearable and searchable by default", () => {
      const w = mountSelect(PLAIN);
      expect(stubOf(w).attributes("data-clearable")).toBe("true");
      expect(stubOf(w).attributes("data-filterable")).toBe("true");
    });

    it("no placeholder -> falls back to i18n default", () => {
      expect(stubOf(mountSelect(PLAIN)).attributes("data-placeholder")).toBe("T:cmp.enumSelect.placeholder");
    });

    it("custom placeholder takes priority", () => {
      expect(stubOf(mountSelect(PLAIN, { placeholder: "请选择" })).attributes("data-placeholder")).toBe("请选择");
    });

    it("passes multiple / disabled", () => {
      const w = mountSelect(PLAIN, { multiple: true, disabled: true });
      expect(stubOf(w).attributes("data-multiple")).toBe("true");
      expect(stubOf(w).attributes("data-disabled")).toBe("true");
    });
  });

  describe("key <-> real value conversion (single)", () => {
    it("key enum: real value is key", () => {
      expect(valueAttr(mountSelect(PLAIN, { modelValue: "ONLINE" }))).toBe("ONLINE");
    });

    it("numeric enum: maps real value back to key for NSelect", () => {
      expect(valueAttr(mountSelect(NUMERIC, { modelValue: 1 }))).toBe("HIGH");
    });

    it("empty value passes through (null / undefined)", () => {
      expect(valueAttr(mountSelect(PLAIN, { modelValue: null }))).toBe(null);
      expect(valueAttr(mountSelect(PLAIN, { modelValue: undefined }))).toBe(null);
    });

    // Unconvertible values pass through as-is: never throw, never blank the dropdown.
    it("unknown real value passes through", () => {
      expect(valueAttr(mountSelect(PLAIN, { modelValue: "GHOST" }))).toBe("GHOST");
    });
  });

  // Write-back via a real parent + v-model: wrapper.emitted() is unavailable here.
  describe("write-back (set direction)", () => {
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

    it("single: key converts back to real value", async () => {
      const { picked, click } = host(0, "HIGH");
      await click();
      expect(picked.value).toBe(1);
    });

    it("multiple: key array converts to real value array", async () => {
      const { picked, click } = host([], ["HIGH"], { multiple: true });
      await click();
      expect(picked.value).toEqual([1]);
    });

    it("clear -> writes back null", async () => {
      const { picked, click } = host(1, null);
      await click();
      expect(picked.value).toBe(null);
    });

    it("unknown key -> falls back to key string", async () => {
      const { picked, click } = host(0, "GHOST");
      await click();
      expect(picked.value).toBe("GHOST");
    });
  });

  describe("multiple conversion", () => {
    it("real value array maps to key array", () => {
      expect(valueAttr(mountSelect(NUMERIC, { multiple: true, modelValue: [0, 1] }))).toEqual(["LOW", "HIGH"]);
    });

    it("unselected -> empty array, not null", () => {
      expect(valueAttr(mountSelect(PLAIN, { multiple: true, modelValue: null }))).toEqual([]);
      expect(valueAttr(mountSelect(PLAIN, { multiple: true, modelValue: undefined }))).toEqual([]);
    });
  });
});
