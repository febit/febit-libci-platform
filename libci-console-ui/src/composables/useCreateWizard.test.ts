/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { afterEach, describe, expect, it } from "vitest";

import { useCreateWizard } from "@/composables";

describe("composables/useCreateWizard", () => {
  afterEach(() => {
    const w = useCreateWizard();
    w.open({ target: "space", parentId: null, mode: "user" });
    w.close();
  });

  it("open 激活并设置 target / presetParentId / mode", () => {
    const w = useCreateWizard();
    expect(w.isOpen.value).toBe(false);

    w.open({ target: "project", parentId: 5 });
    expect(w.isOpen.value).toBe(true);
    expect(w.target.value).toBe("project");
    expect(w.presetParentId.value).toBe(5);
    expect(w.mode.value).toBe("user");
  });

  it("open 不带 parentId 时 presetParentId 为 undefined", () => {
    const w = useCreateWizard();
    w.open({ target: "space" });
    expect(w.isOpen.value).toBe(true);
    expect(w.target.value).toBe("space");
    expect(w.presetParentId.value).toBeUndefined();
  });

  it("open 指定 mode=admin → mode 为 admin", () => {
    const w = useCreateWizard();
    w.open({ target: "project", mode: "admin" });
    expect(w.mode.value).toBe("admin");
    expect(w.target.value).toBe("project");
  });

  it("open parentId=0（有效但为假值）保留 0", () => {
    const w = useCreateWizard();
    w.open({ target: "project", parentId: 0 });
    expect(w.presetParentId.value).toBe(0);
  });

  it("open parentId=null → presetParentId 为 undefined", () => {
    const w = useCreateWizard();
    w.open({ target: "space", parentId: null });
    expect(w.presetParentId.value).toBeUndefined();
  });

  it("close 保留 target（仅复位 opened）", () => {
    const w = useCreateWizard();
    w.open({ target: "project" });
    w.close();
    expect(w.isOpen.value).toBe(false);
    expect(w.target.value).toBe("project");
  });

  it("再次 open 覆盖 target / mode", () => {
    const w = useCreateWizard();
    w.open({ target: "space", mode: "admin" });
    w.open({ target: "project", mode: "user" });
    expect(w.target.value).toBe("project");
    expect(w.mode.value).toBe("user");
  });

  it("generation 区分会话，旧会话不再 isCurrent", () => {
    const w = useCreateWizard();
    const first = w.open({ target: "project" });
    w.open({ target: "space" });

    expect(w.isCurrent(first, "project")).toBe(false);
    const current = w.generation.value;
    expect(w.isCurrent(current, "space")).toBe(true);
    w.close();
    expect(w.isCurrent(current, "space")).toBe(false);
  });
});
