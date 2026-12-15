/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { mount } from "@vue/test-utils";
import { describe, expect, it, vi } from "vitest";
import { defineComponent, h, ref } from "vue";

// NInput renders independently of the theme: a stub captures forwarded attrs and drives update:value.
vi.mock("naive-ui", async importOriginal => {
  const { h } = await import("vue");
  const original = await importOriginal<typeof import("naive-ui")>();
  return {
    ...original,
    NInput: {
      name: "NInput",
      props: ["value", "placeholder", "disabled", "clearable", "size", "style"],
      setup(props: Record<string, unknown>, { emit }: { emit: (e: string, v: unknown) => void }) {
        return () =>
          h("div", {
            "class": "stub-input",
            "data-value": String(props.value ?? ""),
            "data-placeholder": String(props.placeholder ?? ""),
            "data-clearable": String(props.clearable ?? false),
            "data-disabled": String(props.disabled ?? false),
            "data-size": String(props.size ?? ""),
            "data-width": String((props.style as { width?: string } | undefined)?.width ?? ""),
            "onclick": () => emit("update:value", "typed"),
          });
      },
    },
  };
});

vi.mock("@/shared/i18n", async () => {
  const { mockSharedI18n } = await import("@/test-utils/i18n");
  return mockSharedI18n();
});

function mountSearch(props: Record<string, unknown> = {}) {
  return mount(KeywordsSearch, { props: { modelValue: "", ...props } as never });
}

const attrsOf = (w: ReturnType<typeof mountSearch>) => w.find(".stub-input").attributes();

describe("shared/components/ui/KeywordsSearch (keywords search)", () => {
  it("no placeholder -> uses built-in text", () => {
    expect(attrsOf(mountSearch())["data-placeholder"]).toBe("T:cmp.keywordSearch.placeholder");
  });

  it("custom placeholder takes priority", () => {
    expect(attrsOf(mountSearch({ placeholder: "搜索集成" }))["data-placeholder"]).toBe("搜索集成");
  });

  it("default width control-lg, overridable by width", () => {
    expect(attrsOf(mountSearch())["data-width"]).toBe("var(--control-lg)");
    expect(attrsOf(mountSearch({ width: "100%" }))["data-width"]).toBe("100%");
  });

  it("clearable by default, off with clearable=false", () => {
    expect(attrsOf(mountSearch())["data-clearable"]).toBe("true");
    expect(attrsOf(mountSearch({ clearable: false }))["data-clearable"]).toBe("false");
  });

  it("passes size / disabled to NInput", () => {
    const attrs = attrsOf(mountSearch({ size: "small", disabled: true }));
    expect(attrs["data-size"]).toBe("small");
    expect(attrs["data-disabled"]).toBe("true");
  });

  it("initial value goes to NInput value", () => {
    expect(attrsOf(mountSearch({ modelValue: "libci" }))["data-value"]).toBe("libci");
  });

  // Write-back check via a real parent + v-model: wrapper.emitted() is unavailable here.
  it("input writes back via v-model", async () => {
    const keyword = ref("");
    const Host = defineComponent({
      setup() {
        return () =>
          h(KeywordsSearch, {
            "modelValue": keyword.value,
            "onUpdate:modelValue": (v: string) => {
              keyword.value = v;
            },
          });
      },
    });
    const w = mount(Host);
    await w.find(".stub-input").trigger("click");
    expect(keyword.value).toBe("typed");
  });
});
