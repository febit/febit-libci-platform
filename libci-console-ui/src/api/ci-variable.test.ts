/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { describe, expect, it } from "vitest";
import { providerHarness } from "@/shared/http/__fixtures__/httpProvider";
import { UNIVERSAL_VAR_NAMESPACE } from "@/api/schema";
import {
  AdminSystemCiVariablesApi,
  GitRepoCiVariablesApi,
  ProjectCiVariablesApi,
  SystemCiVariablesApi,
} from "@/api/ci-variable";

// Importing `providerHarness` (above) registers the `@/shared/http/provider` mock before
// `@/api/ci-variable` loads, so every read/write is captured as a wire query (params/body) and we can
// assert the `_transform`-applied defaults without a real network.

const paramsOf = (url: string, method?: string) =>
  providerHarness.readCallOf(url, method).params as Record<string, unknown>;

describe("api/ci-variable - default transform (namespace / unmasked)", () => {
  it("system reveal defaults namespace to UNIVERSAL and unmasked to true", () => {
    // namespace 为空串（类型必填，但运行时视为缺省），unmasked 省略（缺省）。
    SystemCiVariablesApi.reveal({ key: "K", namespace: "" });
    const params = paramsOf("/system/ci-variables/{key}/{namespace}");
    expect(params.key).toBe("K");
    expect(params.namespace).toBe(UNIVERSAL_VAR_NAMESPACE);
    expect(params.unmasked).toBe(true);
  });

  it("system reveal keeps explicit namespace / unmasked", () => {
    SystemCiVariablesApi.reveal({ key: "K", namespace: "CUSTOM", unmasked: false });
    const params = paramsOf("/system/ci-variables/{key}/{namespace}");
    expect(params.namespace).toBe("CUSTOM");
    expect(params.unmasked).toBe(false);
  });

  it("system reveal uses explicit namespace and default unmasked", () => {
    SystemCiVariablesApi.reveal({ key: "K", namespace: "CUSTOM" });
    const params = paramsOf("/system/ci-variables/{key}/{namespace}");
    expect(params.namespace).toBe("CUSTOM");
    expect(params.unmasked).toBe(true);
  });

  it("admin update defaults namespace to UNIVERSAL (write transform)", async () => {
    await AdminSystemCiVariablesApi.update({ key: "K", namespace: "", body: { key: "K", rawValue: "v" } });
    const call = providerHarness.writeCallOf("/admin/system/ci-variables/{key}/{namespace}", "PUT");
    expect(call.kind).toBe("update");
    expect((call.params as Record<string, unknown>).namespace).toBe(UNIVERSAL_VAR_NAMESPACE);
    expect(call.body).toEqual({ key: "K", rawValue: "v" });
  });

  it("admin remove defaults namespace to UNIVERSAL (delete transform)", async () => {
    await AdminSystemCiVariablesApi.remove({ key: "K", namespace: "" });
    const call = providerHarness.writeCallOf("/admin/system/ci-variables/{key}/{namespace}", "DELETE");
    expect(call.kind).toBe("remove");
    expect((call.params as Record<string, unknown>).namespace).toBe(UNIVERSAL_VAR_NAMESPACE);
  });

  it("keeps no namespace default on Project / GitRepo update", async () => {
    await ProjectCiVariablesApi.update({
      projectId: 1,
      key: "K",
      namespace: "",
      body: { key: "K", rawValue: "v" },
    });
    expect(
      (
        providerHarness.writeCallOf("/projects/{projectId}/ci-variables/{key}/{namespace}", "PUT").params as Record<
          string,
          unknown
        >
      ).namespace,
    ).toBe("");

    await GitRepoCiVariablesApi.update({
      repoId: "g",
      key: "K",
      namespace: "",
      body: { key: "K", rawValue: "v" },
    });
    expect(
      (
        providerHarness.writeCallOf("/git-repos/{repoId}/ci-variables/{key}/{namespace}", "PUT").params as Record<
          string,
          unknown
        >
      ).namespace,
    ).toBe("");
  });
});
