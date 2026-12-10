/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { beforeEach, describe, expect, it, vi } from "vitest";
import { usePipelineCancel } from "./usePipelineCancel";

const mocks = vi.hoisted(() => ({
  cancel: vi.fn(),
  cancelOrphan: vi.fn(),
  modal: vi.fn(),
  t: vi.fn((key: string) => key),
}));

vi.mock("@/api", () => ({
  PipelinesApi: { cancel: mocks.cancel, cancelOrphan: mocks.cancelOrphan },
}));
vi.mock("vue-i18n", async importOriginal => ({
  ...(await importOriginal<typeof import("vue-i18n")>()),
  useI18n: () => ({ global: { t: mocks.t } }),
}));
vi.mock("@/shared/composables/useFeedback", () => ({
  useFeedback: () => ({ modal: mocks.modal }),
}));
vi.mock("@/domain/error-code", () => ({
  isRuntimeStateMissing: (err: unknown) => (err as { code?: string })?.code === "RUNTIME_STATE_MISSING",
}));

describe("composables/usePipelineCancel", () => {
  beforeEach(() => {
    mocks.cancel.mockReset().mockResolvedValue(undefined);
    mocks.cancelOrphan.mockReset().mockResolvedValue(undefined);
    mocks.modal.mockReset().mockResolvedValue(true);
  });

  it("普通取消成功：直接返回，不弹二次确认", async () => {
    const { cancel } = usePipelineCancel();
    await cancel(1);

    expect(mocks.cancel).toHaveBeenCalledWith({ id: 1 });
    expect(mocks.modal).not.toHaveBeenCalled();
    expect(mocks.cancelOrphan).not.toHaveBeenCalled();
  });

  it("非 missing 错误原样抛出，不弹二次确认", async () => {
    const err = new Error("network down");
    mocks.cancel.mockRejectedValue(err);
    const { cancel } = usePipelineCancel();

    await expect(cancel(1)).rejects.toBe(err);
    expect(mocks.modal).not.toHaveBeenCalled();
    expect(mocks.cancelOrphan).not.toHaveBeenCalled();
  });

  it("missing 且用户拒绝：不发强制取消", async () => {
    mocks.cancel.mockRejectedValue({ code: "RUNTIME_STATE_MISSING" });
    mocks.modal.mockResolvedValue(false);
    const { cancel } = usePipelineCancel();

    await cancel(2);

    expect(mocks.modal).toHaveBeenCalledTimes(1);
    expect(mocks.cancelOrphan).not.toHaveBeenCalled();
  });

  it("missing 且用户确认：走强制取消", async () => {
    mocks.cancel.mockRejectedValue({ code: "RUNTIME_STATE_MISSING" });
    mocks.modal.mockResolvedValue(true);
    const { cancel } = usePipelineCancel();

    await cancel(3);

    expect(mocks.modal).toHaveBeenCalledTimes(1);
    expect(mocks.cancelOrphan).toHaveBeenCalledWith({ id: 3 });
  });
});
