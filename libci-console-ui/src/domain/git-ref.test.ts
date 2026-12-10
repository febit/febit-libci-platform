/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { describe, expect, it, vi } from "vitest";

import { fullRefOf, refCommitShaOf, refKindOf, refLabelOf } from "@/domain/git-ref";

vi.mock("@/shared/i18n", async () => {
  const { mockSharedI18n } = await import("@/test-utils/i18n");
  return mockSharedI18n();
});

const SHA = "a1b2c3d4e5f60718293a4b5c6d7e8f9012345678";
// SHA-256 object ids are 64 hex chars; the backend accepts both formats.
const SHA256 = `${SHA}${SHA.slice(0, 24)}`;

describe("refKindOf", () => {
  it("detects tags and branches by ref prefix", () => {
    expect(refKindOf("refs/tags/v1.0")).toBe("TAG");
    expect(refKindOf("refs/heads/main")).toBe("BRANCH");
  });

  it("detects full SHA-1 and SHA-256 object ids", () => {
    expect(refKindOf(SHA)).toBe("COMMIT");
    expect(refKindOf(SHA256)).toBe("COMMIT");
    expect(refKindOf(SHA.toUpperCase())).toBe("COMMIT");
  });

  it("does not treat short shas as commit ids (backend GitCommitSha rejects them)", () => {
    expect(refKindOf("a1b2c3d")).toBe("BRANCH");
  });

  it("falls back to branch for bare names", () => {
    expect(refKindOf("main")).toBe("BRANCH");
    expect(refKindOf(null)).toBe("BRANCH");
  });
});

describe("refLabelOf", () => {
  it("strips known ref prefixes", () => {
    expect(refLabelOf("refs/tags/v1.0")).toBe("v1.0");
    expect(refLabelOf("refs/heads/feature/x")).toBe("feature/x");
    expect(refLabelOf("main")).toBe("main");
    expect(refLabelOf(null)).toBe("");
  });
});

describe("fullRefOf", () => {
  it("keeps full refs and shas untouched", () => {
    expect(fullRefOf("TAG", "refs/tags/v1.0")).toBe("refs/tags/v1.0");
    expect(fullRefOf("COMMIT", SHA)).toBe(SHA);
    expect(fullRefOf("BRANCH", SHA256)).toBe(SHA256);
  });

  it("expands bare names with the prefix of their kind", () => {
    expect(fullRefOf("TAG", "v1.0")).toBe("refs/tags/v1.0");
    expect(fullRefOf("BRANCH", "main")).toBe("refs/heads/main");
    expect(fullRefOf("BRANCH", "feature/x")).toBe("refs/heads/feature/x");
  });
});

describe("refCommitShaOf", () => {
  it("prefers the hydrated commit sha", () => {
    expect(refCommitShaOf({ commit: { sha: SHA }, commitSha: SHA256 })).toBe(SHA);
  });

  it("falls back to the ref's own sha when commit is absent", () => {
    expect(refCommitShaOf({ commitSha: SHA })).toBe(SHA);
  });

  it("returns null without any sha", () => {
    expect(refCommitShaOf({})).toBeNull();
    expect(refCommitShaOf(null)).toBeNull();
    expect(refCommitShaOf()).toBeNull();
  });
});
