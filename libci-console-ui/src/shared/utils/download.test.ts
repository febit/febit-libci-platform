/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { downloadBlob } from "@/shared/utils/download";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";

const mocks = vi.hoisted(() => ({
  create: vi.fn(() => "blob:url"),
  revoke: vi.fn(),
}));

let clicked: { attached: boolean; href: string | null; download: string } | null = null;
let clickSpy: ReturnType<typeof vi.spyOn>;

describe("shared/utils/download", () => {
  beforeEach(() => {
    clicked = null;
    class FakeURL extends URL {}
    vi.stubGlobal("URL", Object.assign(FakeURL, { createObjectURL: mocks.create, revokeObjectURL: mocks.revoke }));
    vi.useFakeTimers();
    clickSpy = vi.spyOn(HTMLAnchorElement.prototype, "click").mockImplementation(function (this: HTMLAnchorElement) {
      clicked = {
        attached: document.body.contains(this),
        href: this.getAttribute("href"),
        download: this.download,
      };
    });
  });

  afterEach(() => {
    clickSpy.mockRestore();
    vi.useRealTimers();
    vi.unstubAllGlobals();
    document.body.innerHTML = "";
    vi.clearAllMocks();
  });

  it("anchor in document, removed after, URL revoked later", () => {
    const blob = new Blob(["content"]);
    downloadBlob(blob, "report.txt");

    expect(mocks.create).toHaveBeenCalledWith(blob);
    expect(clicked).toEqual({ attached: true, href: "blob:url", download: "report.txt" });
    expect(document.querySelectorAll("a")).toHaveLength(0);

    vi.advanceTimersByTime(999);
    expect(mocks.revoke).not.toHaveBeenCalled();
    vi.advanceTimersByTime(1);
    expect(mocks.revoke).toHaveBeenCalledWith("blob:url");
  });
});
