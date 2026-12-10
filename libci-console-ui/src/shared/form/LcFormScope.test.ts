/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { mount } from "@vue/test-utils";
import { describe, expect, it } from "vitest";
import { defineComponent, inject } from "vue";

import { LC_FORM_MODEL_KEY } from "@/shared/form/useFormModel";

/** Echoes the top `name` hint of the injected host form. */
const Probe = defineComponent({
  setup() {
    const host = inject(LC_FORM_MODEL_KEY, null);
    return () => host?.validation.hints.name?.[0]?.message ?? "(none)";
  },
});

describe("formScope", () => {
  it("provide 穿透 slot：子树内的组件能拿到宿主表单的提示", () => {
    const wrapper = mount(LcFormScope, {
      props: {
        form: {
          validation: {
            hints: { name: [{ severity: "error", message: "必填" }] },
            required: ["name"],
          },
        },
      },
      slots: { default: Probe },
    });
    expect(wrapper.text()).toBe("必填");
  });

  it("无 LcFormScope 包裹时，子树内的组件拿不到宿主", () => {
    const wrapper = mount(Probe);
    expect(wrapper.text()).toBe("(none)");
  });
});
