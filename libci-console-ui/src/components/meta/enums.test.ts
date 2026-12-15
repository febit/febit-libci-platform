/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { PipelineStatus } from "@/api/schema";
import { describe, expect, it, vi } from "vitest";

import { ENUMS, gitInstanceKindMeta, PIPELINE_STATUS_ICON } from "@/components/meta/enums";
import { enumKeyOf } from "@/domain/enums";

vi.mock("@/shared/i18n", async () => {
  const { mockSharedI18n } = await import("@/test-utils/i18n");
  return mockSharedI18n();
});

describe("domain/enums ENUMS registry", () => {
  it("exposes the expected top-level namespaces", () => {
    expect(Object.keys(ENUMS).sort()).toEqual(
      [
        "accountKind",
        "accountStatus",
        "archived",
        "operationAction",
        "activityObjectType",
        "operationSeverity",
        "operationOutcome",
        "activityType",
        "activityWebhookEvent",
        "actorType",
        "ciVariableKind",
        "ciVariableScope",
        "deleted",
        "enabled",
        "namespaceFlag",
        "pipelineStatus",
        "gitInstanceKind",
        "gitRefKind",
        "gitEventDecision",
        "gitCloneType",
        "issuedCredentialScope",
        "issuedCredentialSubjectType",
        "jobArtifactType",
        "jobAttemptStatus",
        "locked",
        "loginFailureReason",
        "masked",
        "mfaEnabled",
        "online",
        "pipelineSource",
        "projectRole",
        "projectSpaceRole",
        "protectedRefMatchType",
        "runnerAccessLevel",
        "runnerMaintenance",
        "sshKeyAlgorithm",
        "stageStatus",
        "sysAuditObjectType",
        "sysAuditType",
        "systemInfoSensitivity",
        "tier",
        "visibility",
      ].sort(),
    );
  });

  it("every enum item has a callable label returning the translated key", () => {
    for (const ns of Object.keys(ENUMS) as Array<keyof typeof ENUMS>) {
      const group = ENUMS[ns] as Record<string, { label: () => string }>;
      for (const key of Object.keys(group)) {
        const item = group[key]!;
        expect(typeof item.label).toBe("function");
        expect(item.label()).toBe(`T:enum.${ns}.${key}`);
      }
    }
  });

  it("boolean-like enums carry the correct value flag (T→true, F→false)", () => {
    expect(ENUMS.online.T.value).toBe(true);
    expect(ENUMS.online.F.value).toBe(false);
    expect(ENUMS.locked.T.value).toBe(true);
    expect(ENUMS.locked.F.value).toBe(false);
    expect(ENUMS.masked.T.value).toBe(true);
    expect(ENUMS.masked.F.value).toBe(false);
    expect(ENUMS.enabled.T.value).toBe(true);
    expect(ENUMS.enabled.F.value).toBe(false);
  });

  it("pipelineSource resolves wire values and constant names alike", () => {
    expect(enumKeyOf(ENUMS.pipelineSource, "api")).toBe("API");
    expect(enumKeyOf(ENUMS.pipelineSource, "security_orchestration_policy")).toBe("SECURITY_ORCHESTRATION_POLICY");
    expect(enumKeyOf(ENUMS.pipelineSource, "PUSH")).toBe("PUSH");
  });

  it("brand enums expose icon + iconColor", () => {
    const gitea = ENUMS.gitInstanceKind.GITEA_CE;
    expect(typeof gitea.icon).not.toBe("undefined");
    expect(gitea.iconColor).toBeTruthy();
    const branch = ENUMS.gitRefKind.BRANCH;
    expect(typeof branch.icon).not.toBe("undefined");
    expect(branch.iconColor).toBeTruthy();
  });

  it("gitInstanceKindMeta resolves by kind and falls back to OTHERS", () => {
    expect(gitInstanceKindMeta("GITHUB").icon).toBe(ENUMS.gitInstanceKind.GITHUB.icon);
    expect(gitInstanceKindMeta("GITHUB").iconColor).toBe(ENUMS.gitInstanceKind.GITHUB.iconColor);
    expect(gitInstanceKindMeta(null).icon).toBe(ENUMS.gitInstanceKind.OTHERS.icon);
    expect(gitInstanceKindMeta(undefined).icon).toBe(ENUMS.gitInstanceKind.OTHERS.icon);
    expect(gitInstanceKindMeta("NOT_A_KIND" as never).icon).toBe(ENUMS.gitInstanceKind.OTHERS.icon);
  });

  it("status enums carry a theme + color for display", () => {
    expect(ENUMS.visibility.PRIVATE.theme).toBe("error");
    expect(ENUMS.visibility.PUBLIC.theme).toBe("success");
    expect(ENUMS.pipelineStatus.failed.theme).toBe("error");
    expect(ENUMS.jobAttemptStatus.success.theme).toBe("success");
  });

  it("role, tier, namespace flags and runner states paint every value with its own colour", () => {
    for (const group of [
      ENUMS.projectRole,
      ENUMS.projectSpaceRole,
      ENUMS.tier,
      ENUMS.namespaceFlag,
      ENUMS.locked,
      ENUMS.runnerMaintenance,
    ] as Array<Record<string, { color?: string }>>) {
      const colors = Object.values(group).map(item => item.color);
      expect(colors.every(color => color != null)).toBe(true);
      expect(new Set(colors).size).toBe(colors.length);
    }
    expect(ENUMS.locked.T.color).not.toBe(ENUMS.enabled.F.color);
    expect(ENUMS.runnerMaintenance.LOCKED.color).not.toBe(ENUMS.runnerMaintenance.DISABLED.color);
  });

  it("pipelineStatus covers all PipelineStatus", () => {
    const all: PipelineStatus[] = [
      "created",
      "running",
      "retry_resetting",
      "canceling",
      "success",
      "failed",
      "canceled",
    ];
    expect(Object.keys(ENUMS.pipelineStatus).sort()).toEqual([...all].sort());
  });

  it("covers only defined pipeline/job statuses in PIPELINE_STATUS_ICON", () => {
    const keys = Object.keys(PIPELINE_STATUS_ICON);
    expect(keys.every(k => k in ENUMS.pipelineStatus || k in ENUMS.jobAttemptStatus)).toBe(true);
    expect(keys.every(k => PIPELINE_STATUS_ICON[k as keyof typeof PIPELINE_STATUS_ICON] !== undefined)).toBe(true);
    // pipeline-only statuses must be in the table too, or a pipeline renders as an empty dot.
    expect(keys).toContain("retry_resetting");
    expect(keys).toContain("running");
    expect(keys).toContain("success");
  });
});
