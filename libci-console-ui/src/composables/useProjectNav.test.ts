/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { beforeEach, describe, expect, it, vi } from "vitest";
import { useProjectNav } from "./useProjectNav";

const mocks = vi.hoisted(() => ({
  push: vi.fn(),
  brief: { value: null as { fullPath: string } | null },
}));

vi.mock("vue-router", () => ({
  useRouter: () => ({ push: mocks.push }),
}));

vi.mock("./useProjectScope", () => ({
  useProjectScope: () => ({ brief: mocks.brief.value }),
}));

describe("useProjectNav", () => {
  beforeEach(() => {
    mocks.push.mockReset();
    mocks.brief.value = null;
  });

  it("go pushes string path from current project fullPath", () => {
    mocks.brief.value = { fullPath: "acme/web" };
    const { go } = useProjectNav();

    go("pipelines");
    expect(mocks.push).toHaveBeenCalledWith("/projects/acme/web/-/pipelines");
  });

  it("pathOf and go share source: same route name yields same path", () => {
    mocks.brief.value = { fullPath: "acme/group/sub" };
    const { pathOf } = useProjectNav();

    expect(pathOf("jobs")).toBe("/projects/acme/group/sub/-/jobs");
    expect(pathOf("home")).toBe("/projects/acme/group/sub/-");
  });

  it("goPipeline uses pipeline detail path", () => {
    mocks.brief.value = { fullPath: "acme/web" };
    const { goPipeline } = useProjectNav();

    goPipeline(12);
    expect(mocks.push).toHaveBeenCalledWith("/projects/acme/web/-/pipelines/12");
  });

  it("brief not loaded: silently ignores without pushing route", () => {
    const { go, goPipeline } = useProjectNav();

    go("pipelines");
    goPipeline(12);
    expect(mocks.push).not.toHaveBeenCalled();
  });
});
