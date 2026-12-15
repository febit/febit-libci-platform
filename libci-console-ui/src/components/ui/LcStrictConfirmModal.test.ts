/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { mount } from "@vue/test-utils";
import { afterEach, describe, expect, it, vi } from "vitest";
import { createI18n } from "vue-i18n";
import { nextTick } from "vue";
import LcStrictConfirmModal from "@/components/ui/LcStrictConfirmModal.vue";
import { toAppError } from "@/shared/http/error";

function mountModal(overrides: Record<string, unknown> = {}, slots: Record<string, string> = {}) {
  const i18n = createI18n({ legacy: false, locale: "en", messages: { en: {} } });
  const action = vi.fn(async () => {});
  const wrapper = mount(LcStrictConfirmModal, {
    props: {
      show: true,
      title: "Delete it",
      expected: "a/b",
      fieldLabel: "Type the path",
      mismatchMessage: "mismatch",
      confirmTooltip: "type it first",
      confirmLabel: "Confirm",
      action,
      ...overrides,
    },
    slots,
    global: { plugins: [i18n] },
  });
  return { wrapper, action };
}

function part<T extends Element>(selector: string): T | null {
  return document.body.querySelector<T>(selector);
}

/** NModal teleports outside the wrapper: assert on the real DOM via stable hooks, not naive internals. */
function confirmButton(): HTMLButtonElement | null {
  return part<HTMLButtonElement>(".libci-form__actions button");
}

function feedbackLine(): Element | null {
  return (
    Array.from(document.body.querySelectorAll<HTMLElement>("*")).find(
      el => el.children.length === 0 && el.textContent?.trim() === "mismatch",
    ) ?? null
  );
}

async function typeText(value: string): Promise<void> {
  const input = part<HTMLInputElement>("input[placeholder='a/b']");
  if (!input) {
    throw new Error("confirm input not rendered");
  }
  input.value = value;
  input.dispatchEvent(new Event("input"));
  await nextTick();
  await nextTick();
}

describe("components/ui/LcStrictConfirmModal", () => {
  afterEach(() => {
    document.body.innerHTML = "";
  });

  it("confirm disabled until exact match, then calls action", async () => {
    const { action } = mountModal();

    expect(confirmButton()?.disabled).toBe(true);

    await typeText("a/bc");
    expect(confirmButton()?.disabled).toBe(true);
    expect(feedbackLine()).not.toBeNull();

    await typeText("a/b");
    expect(confirmButton()?.disabled).toBe(false);
    expect(feedbackLine()).toBeNull();

    confirmButton()?.click();
    await nextTick();
    expect(action).toHaveBeenCalledOnce();
  });

  it("after-error slot renders below server error", () => {
    mountModal(
      // A code without an error.* entry falls back to its message, easy to assert.
      { error: toAppError("SOME_BUSINESS_CODE", "项目仍有成员", "business", "error") },
      { "after-error": '<button data-test="extra-action">go</button>' },
    );

    expect(part('[data-test="extra-action"]')).not.toBeNull();
    const errorText = Array.from(document.body.querySelectorAll(".libci-form-error-tip__msg")).find(el =>
      el.textContent?.includes("项目仍有成员"),
    );
    expect(errorText).toBeTruthy();
  });

  it("slot does not change match threshold", async () => {
    const { action } = mountModal({}, { "after-error": '<button data-test="extra-action">go</button>' });

    expect(confirmButton()?.disabled).toBe(true);
    confirmButton()?.click();
    await nextTick();
    expect(action).not.toHaveBeenCalled();
  });

  it("action returns false -> no success flash", async () => {
    mountModal({ action: vi.fn(async () => false) });

    await typeText("a/b");
    confirmButton()?.click();
    await nextTick();
    await nextTick();
    await nextTick();

    expect(confirmButton()?.className).not.toContain("libci-action-btn--ok");
  });
});
