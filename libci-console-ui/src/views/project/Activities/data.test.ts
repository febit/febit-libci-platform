/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { ProjectActivityVO } from "@/api/schema";
import { describe, expect, it, vi } from "vitest";

import { verbOf } from "@/components/meta/activity";
import { buildDetails, payloadOf, summarySuffix } from "./data";

const { enumsMock } = vi.hoisted(() => ({
  enumsMock: {
    activityType: {
      PIPELINE_TRIGGERED: { label: () => "Pipeline triggered" },
      MEMBER_ROLE_CHANGED: { label: () => "Changed role" },
      VARIABLE_CREATED: { label: () => "Created variable" },
    },
    ciVariableScope: {
      PROJECT: { label: () => "Project scope" },
    },
    projectRole: {
      DEVELOPER: { label: () => "Developer" },
    },
    runnerAccessLevel: {
      OWNER: { label: () => "Owner" },
    },
    activityWebhookEvent: {
      PUSH: { label: () => "Push" },
    },
    pipelineSource: {},
    visibility: {},
  },
}));

vi.mock("@/components/meta/enums", async importOriginal => ({
  ...(await importOriginal<typeof import("@/components/meta/enums")>()),
  ENUMS: enumsMock,
}));

vi.mock("@/shared/i18n", async () => {
  const { mockSharedI18n } = await import("@/test-utils/i18n");
  return mockSharedI18n();
});

function vo(partial: Record<string, unknown> = {}): ProjectActivityVO {
  return {
    projectId: 1,
    type: "PIPELINE_TRIGGERED",
    action: "EXECUTE",
    outcome: "SUCCESS",
    severity: "NORMAL",
    actorType: "USER",
    actorRef: "user:1",
    actorName: "alice",
    objectType: "PIPELINE",
    objectId: 10,
    objectLabel: "p1",
    sourceIp: null,
    createdAt: "2026-01-01T00:00:00Z",
    data: null,
    ...partial,
  } as unknown as ProjectActivityVO;
}

describe("activityData", () => {
  describe("payloadOf", () => {
    it("returns the envelope object when data is a plain object", () => {
      const d = { branch: "main" };
      expect(payloadOf(vo({ data: d }))).toBe(d);
    });

    it("nulls out null and primitive data, but passes arrays through as objects", () => {
      expect(payloadOf(vo({ data: null }))).toBeNull();
      expect(payloadOf(vo({ data: 5 as unknown }))).toBeNull();
      expect(payloadOf(vo({ data: [] as unknown }))).toEqual([]);
    });
  });

  describe("verbOf", () => {
    it("returns the activity-type label", () => {
      expect(verbOf(vo({ type: "PIPELINE_TRIGGERED" }))).toBe("Pipeline triggered");
    });

    it("falls back to the raw type for unknown types", () => {
      expect(verbOf(vo({ type: "NOT_A_TYPE" as ProjectActivityVO["type"] }))).toBe("NOT_A_TYPE");
    });
  });

  describe("summarySuffix", () => {
    it("returns the branch for pipeline activities", () => {
      expect(summarySuffix(vo({ type: "PIPELINE_TRIGGERED", data: { branch: "main" } }))).toBe("main");
    });

    it("returns the scope label for variable activities", () => {
      expect(summarySuffix(vo({ type: "VARIABLE_CREATED", data: { scope: "PROJECT" } }))).toBe("Project scope");
    });

    it("returns the role label for member activities", () => {
      expect(summarySuffix(vo({ type: "MEMBER_ROLE_CHANGED", data: { roleTo: ["DEVELOPER"] } }))).toBe("Developer");
    });

    it("returns empty string when there is no data", () => {
      expect(summarySuffix(vo({ data: null }))).toBe("");
    });
  });

  describe("buildDetails", () => {
    it("returns a roleCompare entry with from/to roles for MEMBER_ROLE_CHANGED", () => {
      const details = buildDetails(
        vo({ type: "MEMBER_ROLE_CHANGED", data: { roleFrom: ["GUEST"], roleTo: ["DEVELOPER"] } }),
        { roleFrom: ["GUEST"], roleTo: ["DEVELOPER"] },
      );
      const role = details.find(d => d.key === "role");
      expect(role?.kind).toBe("roleCompare");
      expect(role?.roles).toEqual({ from: ["GUEST"], to: ["DEVELOPER"] });
    });

    it("returns pipeline/branch/trigger entries for PIPELINE_TRIGGERED", () => {
      const details = buildDetails(
        vo({ type: "PIPELINE_TRIGGERED", data: { pipelineName: "p1", branch: "main", trigger: "MANUAL" } }),
        { pipelineName: "p1", branch: "main", trigger: "MANUAL" },
      );
      const keys = details.map(d => d.key);
      expect(keys).toEqual(["pipelineName", "branch", "trigger"]);
      const trigger = details.find(d => d.key === "trigger");
      expect(trigger?.kind).toBe("enum");
      expect(trigger?.enumOpts).toBe(enumsMock.pipelineSource);
    });

    it("returns an empty list for unknown activity types", () => {
      expect(buildDetails(vo({ type: "NOT_A_TYPE" as ProjectActivityVO["type"], data: {} }), {})).toEqual([]);
    });
  });
});
