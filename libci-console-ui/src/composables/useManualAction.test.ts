/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { JobVO } from "@/api/schema";
import { useManualAction } from "@/composables/useManualAction";
import { describe, expect, it, vi } from "vitest";
import { effectScope, nextTick, ref } from "vue";

const mocks = vi.hoisted(() => ({
  can: vi.fn<(code: string) => boolean>(),
  manualConfirm: vi.fn(async () => {}),
  manualReject: vi.fn(async () => {}),
}));

vi.mock("@/api", async importOriginal => ({
  ...(await importOriginal<typeof import("@/api")>()),
  JobAttemptsApi: { manualConfirm: mocks.manualConfirm, manualReject: mocks.manualReject },
}));

vi.mock("@/stores/access", async importOriginal => ({
  ...(await importOriginal<typeof import("@/stores/access")>()),
  useAccessStore: () => ({ can: mocks.can }),
}));

function buildJob(attempt: Record<string, unknown>): JobVO {
  return { id: 9, latestAttempt: attempt } as unknown as JobVO;
}

describe("composables/useManualAction", () => {
  it("waiting counts unconfirmed manual attempts, actionable also checks permission", async () => {
    const job = ref<JobVO | null>(buildJob({ attempt: 2, status: "manual", manualConfirmedAt: null }));

    mocks.can.mockReturnValue(false);
    const deniedScope = effectScope();
    let denied!: ReturnType<typeof useManualAction>;
    deniedScope.run(() => {
      denied = useManualAction(job);
    });
    expect(denied.waiting.value).toBe(true);
    expect(denied.actionable.value).toBe(false);
    deniedScope.stop();

    mocks.can.mockReturnValue(true);
    const allowedScope = effectScope();
    let allowed!: ReturnType<typeof useManualAction>;
    allowedScope.run(() => {
      allowed = useManualAction(job);
    });
    expect(allowed.actionable.value).toBe(true);

    job.value = buildJob({ attempt: 2, status: "manual", manualConfirmedAt: "2026-01-01T00:00:00Z" });
    await nextTick();
    expect(allowed.waiting.value).toBe(false);
    expect(allowed.actionable.value).toBe(false);
    allowedScope.stop();
  });

  it("confirm/reject locates current attempt via real path rules", () => {
    const scope = effectScope();
    let action!: ReturnType<typeof useManualAction>;
    scope.run(() => {
      action = useManualAction(buildJob({ attempt: 4, status: "manual" }));
    });

    void action.confirm();
    void action.reject();

    expect(mocks.manualConfirm).toHaveBeenCalledWith({ jobId: 9, attempt: 4 });
    expect(mocks.manualReject).toHaveBeenCalledWith({ jobId: 9, attempt: 4 });
    scope.stop();
  });
});
