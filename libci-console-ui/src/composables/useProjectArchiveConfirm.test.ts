/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { useProjectArchiveConfirm } from "@/composables/useProjectArchiveConfirm";
import { describe, expect, it, vi } from "vitest";

const mocks = vi.hoisted(() => ({
  modal: vi.fn(async () => true),
  t: vi.fn((key: string, named?: { fullPath?: string }) => (named?.fullPath ? `${key}:${named.fullPath}` : key)),
}));

vi.mock("@/shared/composables/useFeedback", async importOriginal => ({
  ...(await importOriginal<typeof import("@/shared/composables/useFeedback")>()),
  useFeedback: () => ({ message: vi.fn(), notify: vi.fn(), modal: mocks.modal }),
}));

vi.mock("@/shared/i18n", async importOriginal => ({
  ...(await importOriginal<typeof import("@/shared/i18n")>()),
  default: { global: { t: mocks.t } },
}));

describe("composables/useProjectArchiveConfirm", () => {
  it("confirm button text repeats action name for archive and unarchive", async () => {
    const confirm = useProjectArchiveConfirm();

    expect(await confirm({ archived: false, fullPath: "acme/project" })).toBe(true);
    expect(mocks.modal).toHaveBeenLastCalledWith(
      expect.objectContaining({
        type: "warning",
        title: "entity.project.action.archive.confirm.title",
        message: "entity.project.action.archive.confirm.message:acme/project",
        confirmText: "entity.project.action.archive.label",
      }),
    );

    await confirm({ archived: true, fullPath: "acme/project" });
    expect(mocks.modal).toHaveBeenLastCalledWith(
      expect.objectContaining({
        title: "entity.project.action.unarchive.confirm.title",
        message: "entity.project.action.unarchive.confirm.message:acme/project",
        confirmText: "entity.project.action.unarchive.label",
      }),
    );
  });
});
