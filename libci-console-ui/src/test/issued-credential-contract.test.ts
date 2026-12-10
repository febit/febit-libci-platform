/*
 * Copyright 2026-present febit.org (support@febit.org)
 * SPDX-License-Identifier: Apache-2.0
 */
import { readFileSync } from "node:fs";
import { join } from "node:path";
import { describe, expect, it } from "vitest";

const API = join(import.meta.dirname, "../api/issued-credential.ts");
const SCHEMA = join(import.meta.dirname, "../api/schema/issued-credential.ts");
const BACKEND_API = join(
  import.meta.dirname,
  "../../../libci-console/src/main/java/org/febit/libci/platform/console/api/admin/IssuedCredentialAdminApi.java",
);
const OPENAPI = join(import.meta.dirname, "../../../doc/openapi/console-v1.yaml");
const VIEW = join(import.meta.dirname, "../views/admin/IssuedCredentials.vue");
const LOOKUP = join(import.meta.dirname, "../views/admin/components/AdminIssuedCredentialLookupModal.vue");
const QUERY = join(import.meta.dirname, "../views/admin/components/AdminIssuedCredentialQueryModal.vue");
const SHARED = join(import.meta.dirname, "../views/admin/issuedCredentialShared.ts");
const BACKEND_VO = join(
  import.meta.dirname,
  "../../../libci-console/src/main/java/org/febit/libci/platform/console/model/iam/IssuedCredentialAdminVO.java",
);
const BACKEND_ASSEMBLER = join(
  import.meta.dirname,
  "../../../libci-console/src/main/java/org/febit/libci/platform/console/assembler/IssuedCredentialAssembler.java",
);

function source(path: string): string {
  return readFileSync(path, "utf8");
}

describe("issued credential contract stays scoped", () => {
  it("uses the by-scope endpoint on both sides", () => {
    expect(source(API)).toContain('"/admin/issued-credentials/by-scope"');
    expect(source(BACKEND_API)).toContain('@GetMapping("/by-scope")');
    expect(source(OPENAPI)).toContain("/api/v1/admin/issued-credentials/by-scope:");
  });

  it("keeps no owner path in the contract", () => {
    for (const path of [API, BACKEND_API, OPENAPI]) {
      expect(source(path)).not.toContain("by-owner");
    }
  });

  it("exposes rotation group and scope fields in the schema", () => {
    const schema = source(SCHEMA);
    expect(schema).toContain("rotationGroup?: string | null");
    expect(schema).toContain("scopeType?: IssuedCredentialScope | null");
    expect(schema).toContain("scopeId?: string | null");
    expect(schema).not.toContain("ownerType");
    expect(schema).not.toContain("ownerId");
  });

  it("embeds entity snapshots in the admin ledger contract", () => {
    const schema = source(SCHEMA);
    const vo = source(BACKEND_VO);
    const assembler = source(BACKEND_ASSEMBLER);
    expect(schema).toContain("project?: ProjectLiteVO | null");
    expect(schema).toContain("gitRepo?: GitRepoLiteVO | null");
    expect(schema).toContain("runner?: RunnerLiteVO | null");
    expect(vo).toContain("implements ProjectAware, GitRepoAware, RunnerAware");
    expect(assembler).toContain("projectAssembler.fillAll(rows)");
    expect(assembler).toContain("gitRepoAssembler.fillAll(rows)");
    expect(assembler).toContain("runnerAssembler.fillAll(rows)");
  });

  it("renders embedded entities through display components", () => {
    const shared = source(SHARED);
    expect(shared).toContain("ProjectDisplay");
    expect(shared).toContain("GitRepoDisplay");
    expect(shared).toContain("RunnerDisplay");
    expect(source(VIEW)).toContain("renderCredentialEntityCell");
    expect(source(QUERY)).toContain("renderCredentialEntityCell");
    expect(source(LOOKUP)).toContain("ProjectDisplay");
    expect(source(LOOKUP)).toContain("RunnerDisplay");
  });

  it("exposes subject and rotation filters in the ledger view", () => {
    const view = source(VIEW);
    expect(view).toContain('name="subjectId"');
    expect(view).toContain('name="rotationGroup"');
    expect(view).toContain("subjectId: filter.subjectId || undefined");
    expect(view).toContain("rotationGroup: filter.rotationGroup || undefined");
  });

  it("wires the admin by-token lookup entry point", () => {
    expect(source(API)).toContain('"/admin/issued-credentials/by-token"');
    expect(source(VIEW)).toContain("AdminIssuedCredentialLookupModal");
    expect(source(LOOKUP)).toContain("findByToken");
  });

  it("wires the by-scope and expiring read views without mixing them into the paged ledger", () => {
    const view = source(VIEW);
    const query = source(QUERY);
    expect(view).toContain('mode="byScope"');
    expect(view).toContain('mode="expiring"');
    expect(query).toContain("AdminIssuedCredentialsApi.byScope");
    expect(query).toContain("AdminIssuedCredentialsApi.expiring");
    expect(query).not.toContain("AdminIssuedCredentialsApi.search");
  });

  it("wires the admin revoke action with a confirmation guard", () => {
    const view = source(VIEW);
    expect(view).toContain("AdminIssuedCredentialsApi.revoke");
    expect(view).toContain("confirm: true");
    expect(view).toContain("feat.issuedCredential.action.revoke.confirm.title");
  });
});
