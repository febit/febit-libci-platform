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

describe("shared/components/ui/KeywordsSearch（关键词搜索框）", () => {
  it("未传 placeholder → 回落内置词条", () => {
    expect(attrsOf(mountSearch())["data-placeholder"]).toBe("T:cmp.keywordSearch.placeholder");
  });

  it("自定义 placeholder 优先", () => {
    expect(attrsOf(mountSearch({ placeholder: "搜索集成" }))["data-placeholder"]).toBe("搜索集成");
  });

  it("默认宽度为 control-lg，可由 width 覆盖", () => {
    expect(attrsOf(mountSearch())["data-width"]).toBe("var(--control-lg)");
    expect(attrsOf(mountSearch({ width: "100%" }))["data-width"]).toBe("100%");
  });

  it("默认可清空，clearable=false 时关闭", () => {
    expect(attrsOf(mountSearch())["data-clearable"]).toBe("true");
    expect(attrsOf(mountSearch({ clearable: false }))["data-clearable"]).toBe("false");
  });

  it("size / disabled 透传 NInput", () => {
    const attrs = attrsOf(mountSearch({ size: "small", disabled: true }));
    expect(attrs["data-size"]).toBe("small");
    expect(attrs["data-disabled"]).toBe("true");
  });

  it("初始值落到 NInput 的 value", () => {
    expect(attrsOf(mountSearch({ modelValue: "libci" }))["data-value"]).toBe("libci");
  });

  // Write-back check via a real parent + v-model: wrapper.emitted() is unavailable here.
  it("输入经 v-model 回写父级", async () => {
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
