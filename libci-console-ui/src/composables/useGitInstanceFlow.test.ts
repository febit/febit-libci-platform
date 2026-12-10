/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { GitInstanceKind } from "@/api/schema";
import { ref } from "vue";
import { describe, expect, it } from "vitest";

import { resolveGitInstanceFlow, useGitInstanceFlow } from "./useGitInstanceFlow";

describe("resolveGitInstanceFlow", () => {
  const giteaKinds: GitInstanceKind[] = ["GITEA_CE", "GITEA_CLOUD", "GITEA_ENTERPRISE"];
  const gitlabKinds: GitInstanceKind[] = ["GITLAB_CE", "GITLAB_PREMIUM", "GITLAB_ULTIMATE"];
  const basicOnlyKinds: GitInstanceKind[] = ["GITHUB", "OTHERS"];

  it.each(giteaKinds)("%s uses all four tabs", kind => {
    const flow = resolveGitInstanceFlow(kind);

    expect(flow.tabs).toEqual(["basic", "admin", "oauth", "quickLink"]);
    expect(flow.includes("admin")).toBe(true);
    expect(flow.nextTabAfter("basic")).toBe("admin");
    expect(flow.nextTabAfter("admin")).toBe("oauth");
    expect(flow.nextTabAfter("oauth")).toBe("quickLink");
    expect(flow.nextTabAfter("quickLink")).toBeNull();
  });

  it.each(gitlabKinds)("%s shows quick connect without admin or bot", kind => {
    const flow = resolveGitInstanceFlow(kind);

    expect(flow.tabs).toEqual(["basic", "oauth", "quickLink"]);
    expect(flow.includes("admin")).toBe(false);
    expect(flow.includes("oauth")).toBe(true);
    expect(flow.includes("quickLink")).toBe(true);
    expect(flow.nextTabAfter("basic")).toBe("oauth");
    expect(flow.nextTabAfter("oauth")).toBe("quickLink");
    expect(flow.nextTabAfter("quickLink")).toBeNull();
  });

  it.each(basicOnlyKinds)("%s uses basic only", kind => {
    const flow = resolveGitInstanceFlow(kind);

    expect(flow.tabs).toEqual(["basic"]);
    expect(flow.includes("admin")).toBe(false);
    expect(flow.includes("oauth")).toBe(false);
    expect(flow.includes("quickLink")).toBe(false);
    expect(flow.nextTabAfter("basic")).toBeNull();
  });

  it("treats a missing kind as basic-only", () => {
    expect(resolveGitInstanceFlow(undefined).tabs).toEqual(["basic"]);
    expect(resolveGitInstanceFlow("").includes("quickLink")).toBe(false);
    expect(resolveGitInstanceFlow(null).nextTabAfter("basic")).toBeNull();
  });
});

describe("useGitInstanceFlow", () => {
  it("tracks reactive kind changes", () => {
    const kind = ref<GitInstanceKind | "">("GITLAB_CE");
    const flow = useGitInstanceFlow(kind);

    expect(flow.value.tabs).toEqual(["basic", "oauth", "quickLink"]);
    kind.value = "GITEA_CLOUD";
    expect(flow.value.tabs).toEqual(["basic", "admin", "oauth", "quickLink"]);
  });
});
