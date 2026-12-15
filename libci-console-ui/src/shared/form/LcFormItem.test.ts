/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { mount } from "@vue/test-utils";
import { NFormItem } from "naive-ui";
import { describe, expect, it, vi } from "vitest";
import { reactive } from "vue";

import { LC_FORM_HIGHLIGHT_CHANGED_KEY, LC_FORM_MODEL_KEY } from "@/shared/form/useFormModel";

interface TestHint {
  severity: "error" | "warning" | "info";
  message: string;
}

function mountItem(
  opts: {
    ctx?: {
      validation: {
        hints?: Record<string, TestHint[]>;
        required?: readonly string[];
      };
      highlightChanged?: boolean;
      isDirty?: (path: string) => boolean;
    };
    props?: Record<string, unknown>;
    feedbackAttrs?: Record<string, unknown>;
    inDrawer?: boolean;
  } = {},
) {
  return mount(LcFormItem, {
    props: { path: "name", label: "Name", ...opts.props },
    slots: { default: "content" },
    global: {
      provide: {
        ...(opts.ctx
          ? {
              [LC_FORM_MODEL_KEY as symbol]: {
                // `required` is always present: fill an empty list when omitted.
                validation: { required: [], ...opts.ctx?.validation },
                highlightChanged: opts.ctx?.highlightChanged,
                isDirty: opts.ctx?.isDirty,
              },
            }
          : {}),
        ...(opts.inDrawer ? { [LC_FORM_HIGHLIGHT_CHANGED_KEY as symbol]: true } : {}),
      },
    },
    attrs: opts.feedbackAttrs,
  });
}

describe("lcFormItem", () => {
  it("controlled: error hint binds feedback / validation-status / show-feedback, keeps required", () => {
    const hints = reactive<Record<string, TestHint[]>>({ name: [{ severity: "error", message: "必填" }] });
    const item = mountItem({ ctx: { validation: { hints, required: ["name"] } } }).findComponent(NFormItem);
    expect(item.props("feedback")).toBe("必填");
    expect(item.props("validationStatus")).toBe("error");
    expect(item.props("showFeedback")).toBe(true);
    expect(item.props("required")).toBe(true);
  });

  it("controlled: no hint hides feedback placeholder by default (show-feedback=false), keeps required", () => {
    const hints = reactive<Record<string, TestHint[]>>({});
    const item = mountItem({ ctx: { validation: { hints, required: ["name"] } } }).findComponent(NFormItem);
    expect(item.props("feedback")).toBeUndefined();
    expect(item.props("showFeedback")).toBe(false);
    expect(item.props("required")).toBe(true);
  });

  it("display mode: disables feedback, no hint binding, not required", () => {
    const hints = reactive<Record<string, TestHint[]>>({ name: [{ severity: "error", message: "err" }] });
    const item = mountItem({
      ctx: { validation: { hints } },
      props: { display: true },
    }).findComponent(NFormItem);
    expect(item.props("showFeedback")).toBe(false);
    expect(item.props("feedback")).toBeUndefined();
    expect(item.props("required")).toBe(false);
  });

  it("highlightChanged: adds changed class only when enabled and field is dirty", () => {
    const changed = mountItem({
      ctx: { validation: { hints: {} }, highlightChanged: true, isDirty: () => true },
    }).findComponent(NFormItem);
    expect(changed.classes()).toContain("libci-input--changed");

    const clean = mountItem({
      ctx: { validation: { hints: {} }, highlightChanged: true, isDirty: () => false },
    }).findComponent(NFormItem);
    expect(clean.classes()).not.toContain("libci-input--changed");

    const optOut = mountItem({
      ctx: { validation: { hints: {} }, isDirty: () => true },
    }).findComponent(NFormItem);
    expect(optOut.classes()).not.toContain("libci-input--changed");
  });

  it("in drawer: dirty fields get changed class even when form highlightChanged is off", () => {
    const changed = mountItem({
      ctx: { validation: { hints: {} }, isDirty: () => true },
      inDrawer: true,
    }).findComponent(NFormItem);
    expect(changed.classes()).toContain("libci-input--changed");

    const clean = mountItem({
      ctx: { validation: { hints: {} }, isDirty: () => false },
      inDrawer: true,
    }).findComponent(NFormItem);
    expect(clean.classes()).not.toContain("libci-input--changed");

    const display = mountItem({
      ctx: { validation: { hints: {} }, isDirty: () => true },
      inDrawer: true,
      props: { display: true },
    }).findComponent(NFormItem);
    expect(display.classes()).not.toContain("libci-input--changed");
  });

  it("pass-through (no host): keeps feedback in $attrs, display still disabled", () => {
    const item = mountItem({
      feedbackAttrs: { showFeedback: true, feedback: "x", validationStatus: "error" },
    }).findComponent(NFormItem);
    expect(item.props("showFeedback")).toBe(true);
    expect(item.props("feedback")).toBe("x");
  });

  it("hints update reactively with host context", async () => {
    const hints = reactive<Record<string, TestHint[]>>({});
    const wrapper = mountItem({ ctx: { validation: { hints, required: ["name"] } } });
    expect(wrapper.findComponent(NFormItem).props("showFeedback")).toBe(false);
    hints.name = [{ severity: "error", message: "必填" }];
    await wrapper.vm.$nextTick();
    const item = wrapper.findComponent(NFormItem);
    expect(item.props("feedback")).toBe("必填");
    expect(item.props("showFeedback")).toBe(true);
  });

  it("dev warning: warns when path exists but host form is missing (exposes missing provide)", () => {
    vi.stubEnv("DEV", true);
    const warn = vi.spyOn(console, "warn").mockImplementation(() => {});
    mountItem({ props: { path: "name" } });
    expect(warn).toHaveBeenCalled();
    warn.mockRestore();
    vi.unstubAllEnvs();
  });
});

describe("lcFormItem structured hints (severity semantics)", () => {
  it("warning level: shows text and warning status (naive-ui native support)", () => {
    const item = mountItem({
      ctx: { validation: { hints: { name: [{ severity: "warning", message: "建议缩短" }] } } },
    }).findComponent(NFormItem);
    expect(item.props("feedback")).toBe("建议缩短");
    expect(item.props("validationStatus")).toBe("warning");
    expect(item.props("showFeedback")).toBe(true);
  });

  it("info level: shows text but no status color (naive-ui has no info status)", () => {
    const item = mountItem({
      ctx: { validation: { hints: { name: [{ severity: "info", message: "创建后不可修改" }] } } },
    }).findComponent(NFormItem);
    expect(item.props("feedback")).toBe("创建后不可修改");
    expect(item.props("validationStatus")).toBeUndefined();
    expect(item.props("showFeedback")).toBe(true);
  });

  it("multiple hints on one field: takes highest priority (error > warning > info)", () => {
    const item = mountItem({
      ctx: {
        validation: {
          hints: {
            name: [
              { severity: "info", message: "i" },
              { severity: "error", message: "e" },
              { severity: "warning", message: "w" },
            ],
          },
        },
      },
    }).findComponent(NFormItem);
    expect(item.props("feedback")).toBe("e");
    expect(item.props("validationStatus")).toBe("error");
  });

  it("non-field path: no hint means silent no feedback for that field (show-feedback=false)", () => {
    const item = mountItem({
      ctx: { validation: { hints: { other: [{ severity: "error", message: "e" }] } } },
    }).findComponent(NFormItem);
    expect(item.props("feedback")).toBeUndefined();
    expect(item.props("showFeedback")).toBe(false);
  });
});
