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

  it("open activates and sets target / presetParentId / mode", () => {
    const w = useCreateWizard();
    expect(w.isOpen.value).toBe(false);

    w.open({ target: "project", parentId: 5 });
    expect(w.isOpen.value).toBe(true);
    expect(w.target.value).toBe("project");
    expect(w.presetParentId.value).toBe(5);
    expect(w.mode.value).toBe("user");
  });

  it("open without parentId leaves presetParentId undefined", () => {
    const w = useCreateWizard();
    w.open({ target: "space" });
    expect(w.isOpen.value).toBe(true);
    expect(w.target.value).toBe("space");
    expect(w.presetParentId.value).toBeUndefined();
  });

  it("open sets mode=admin -> mode is admin", () => {
    const w = useCreateWizard();
    w.open({ target: "project", mode: "admin" });
    expect(w.mode.value).toBe("admin");
    expect(w.target.value).toBe("project");
  });

  it("open keeps parentId=0", () => {
    const w = useCreateWizard();
    w.open({ target: "project", parentId: 0 });
    expect(w.presetParentId.value).toBe(0);
  });

  it("open parentId=null -> presetParentId undefined", () => {
    const w = useCreateWizard();
    w.open({ target: "space", parentId: null });
    expect(w.presetParentId.value).toBeUndefined();
  });

  it("close keeps target", () => {
    const w = useCreateWizard();
    w.open({ target: "project" });
    w.close();
    expect(w.isOpen.value).toBe(false);
    expect(w.target.value).toBe("project");
  });

  it("reopen overwrites target / mode", () => {
    const w = useCreateWizard();
    w.open({ target: "space", mode: "admin" });
    w.open({ target: "project", mode: "user" });
    expect(w.target.value).toBe("project");
    expect(w.mode.value).toBe("user");
  });

  it("generation separates sessions, old session is not isCurrent", () => {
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
