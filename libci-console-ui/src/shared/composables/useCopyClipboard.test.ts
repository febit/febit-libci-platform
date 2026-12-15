/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { beforeEach, describe, expect, it, vi } from "vitest";

import { useCopyClipboard } from "./useCopyClipboard";

const copyImpl = vi.hoisted(() => vi.fn().mockResolvedValue(undefined));
vi.mock("@vueuse/core", () => ({
  useClipboard: () => ({ copy: copyImpl, isSupported: { value: true } }),
}));

const fbMessage = vi.fn();
vi.mock("@/shared/composables/useFeedback", async importOriginal => ({
  ...(await importOriginal<typeof import("@/shared/composables/useFeedback")>()),
  useFeedback: () => ({ message: fbMessage, notify: vi.fn(), modal: vi.fn() }),
}));

vi.mock("@/shared/i18n", async () => {
  const { mockSharedI18n } = await import("@/test-utils/i18n");
  return mockSharedI18n({ t: (key: string) => key });
});

describe("useCopyClipboard", () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it("warns and returns false when text is empty", async () => {
    const { copy } = useCopyClipboard();
    const ok = await copy(undefined);
    expect(ok).toBe(false);
    expect(fbMessage).toHaveBeenCalledWith({ kind: "warning", message: "cmp.copy.status.nothing.label" });
    expect(copyImpl).not.toHaveBeenCalled();
  });

  it("copies text and shows the success message", async () => {
    const { copy } = useCopyClipboard();
    const ok = await copy("hello");
    expect(ok).toBe(true);
    expect(copyImpl).toHaveBeenCalledWith("hello");
    expect(fbMessage).toHaveBeenCalledWith({ kind: "success", message: "cmp.copy.status.copied.label" });
  });

  it("honors a custom success text", async () => {
    const { copy } = useCopyClipboard();
    await copy("hello", "Custom!");
    expect(fbMessage).toHaveBeenCalledWith({ kind: "success", message: "Custom!" });
  });
});
