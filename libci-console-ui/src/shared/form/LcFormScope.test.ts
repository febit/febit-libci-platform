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
  it("provide passes through slot: subtree components get host form hints", () => {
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

  it("without LcFormScope, subtree components get no host", () => {
    const wrapper = mount(Probe);
    expect(wrapper.text()).toBe("(none)");
  });
});
