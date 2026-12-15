/*
 * Copyright 2026-present febit.org (support@febit.org)
 * SPDX-License-Identifier: Apache-2.0
 */
import { flushPromises, mount } from "@vue/test-utils";
import { NInput } from "naive-ui";
import { beforeEach, describe, expect, it, vi } from "vitest";

import { AdminIssuedCredentialsApi } from "@/api";
import i18n from "@/i18n";
import EnumSelect from "@/shared/components/enum/EnumSelect.vue";
import AdminIssuedCredentialQueryModal from "./AdminIssuedCredentialQueryModal.vue";

vi.mock("@/api", () => ({
  AdminIssuedCredentialsApi: {
    byScope: vi.fn(),
    expiring: vi.fn(),
  },
}));

vi.mock("@/shared/composables/useFeedback", async importOriginal => ({
  ...(await importOriginal<typeof import("@/shared/composables/useFeedback")>()),
  useFeedback: () => ({ notify: vi.fn(), message: vi.fn(), modal: vi.fn() }),
}));

function clickFind(): void {
  const buttons = Array.from(document.querySelectorAll("button"));
  const target = buttons.find(button => (button.textContent ?? "").includes("查询"));
  if (!target) {
    throw new Error(`查询 button not found: ${buttons.map(button => button.textContent).join("|")}`);
  }
  target.click();
}

describe("views/admin/components/AdminIssuedCredentialQueryModal", () => {
  beforeEach(() => {
    document.body.innerHTML = "";
    vi.clearAllMocks();
  });

  it("does not request before the user submits", async () => {
    mount(AdminIssuedCredentialQueryModal, {
      props: { mode: "byScope", show: true },
      global: { plugins: [i18n] },
    });
    await flushPromises();

    expect(AdminIssuedCredentialsApi.byScope).not.toHaveBeenCalled();
    expect(AdminIssuedCredentialsApi.expiring).not.toHaveBeenCalled();
  });

  it("queries by scope and shows returned rows", async () => {
    vi.mocked(AdminIssuedCredentialsApi.byScope).mockResolvedValue([{ id: 1, name: "scope-credential" }] as never);
    const wrapper = mount(AdminIssuedCredentialQueryModal, {
      props: { mode: "byScope", show: true },
      global: { plugins: [i18n] },
    });
    await flushPromises();
    wrapper.findComponent(EnumSelect).vm.$emit("update:modelValue", "PROJECT");
    wrapper.findComponent(NInput).vm.$emit("update:value", "7");
    await flushPromises();

    clickFind();
    await flushPromises();

    expect(AdminIssuedCredentialsApi.byScope).toHaveBeenCalledWith({ scopeType: "PROJECT", scopeId: "7" });
    expect(document.body.textContent).toContain("scope-credential");
  });
});
