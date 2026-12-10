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

  it("go 按当前项目 fullPath 推送字符串路径", () => {
    mocks.brief.value = { fullPath: "acme/web" };
    const { go } = useProjectNav();

    go("pipelines");
    expect(mocks.push).toHaveBeenCalledWith("/projects/acme/web/-/pipelines");
  });

  it("pathOf 与 go 同源：同一路由名得到同一路径", () => {
    mocks.brief.value = { fullPath: "acme/group/sub" };
    const { pathOf } = useProjectNav();

    expect(pathOf("jobs")).toBe("/projects/acme/group/sub/-/jobs");
    expect(pathOf("home")).toBe("/projects/acme/group/sub/-");
  });

  it("goPipeline 走流水线详情路径", () => {
    mocks.brief.value = { fullPath: "acme/web" };
    const { goPipeline } = useProjectNav();

    goPipeline(12);
    expect(mocks.push).toHaveBeenCalledWith("/projects/acme/web/-/pipelines/12");
  });

  it("brief 未加载 → 静默忽略，不推送路由", () => {
    const { go, goPipeline } = useProjectNav();

    go("pipelines");
    goPipeline(12);
    expect(mocks.push).not.toHaveBeenCalled();
  });
});
