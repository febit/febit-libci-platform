/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
// The frontend mirrors backend ValidateUtils; a one-sided change silently admits input the other side rejects.
import { readFileSync } from "node:fs";
import { join } from "node:path";
import { describe, expect, it } from "vitest";

import * as core from "@/validation/core";
import { MAX_GITEA_BOT_EMAIL_SUFFIX_LENGTH, MAX_GITEA_BOT_USERNAME_PREFIX_LENGTH } from "@/validation";

const COMMON_ROOT = join(import.meta.dirname, "../../../libci-common/src/main/java/org/febit/libci/platform/common");

const FIELD_LIMITS = readFileSync(join(COMMON_ROOT, "validation/FieldLimits.java"), "utf8");
const VALIDATE_UTILS = readFileSync(join(COMMON_ROOT, "validation/ValidateUtils.java"), "utf8");
const GIT_INSTANCE_CONFIG = readFileSync(join(COMMON_ROOT, "domain/git/GitInstanceQuickLinkConfig.java"), "utf8");

const LIMIT_NAMES = [
  "MAX_NAME_LENGTH",
  "MAX_DESC_LENGTH",
  "MAX_SLUG_LENGTH",
  "MAX_NAMESPACE_LENGTH",
  "MAX_RUNNER_DESC_LENGTH",
  "MAX_RUNNER_TAG_COUNT",
  "MAX_GIT_URL_LENGTH",
  "MAX_CMDB_UID_LENGTH",
  "MAX_GIT_INSTANCE_URL_LENGTH",
  "MAX_GIT_ADMIN_USERNAME_LENGTH",
  "MAX_OAUTH_CLIENT_ID_LENGTH",
  "MAX_CREDENTIAL_SECRET_LENGTH",
  "MAX_WEBHOOK_NAME_LENGTH",
  "MAX_ACCOUNT_NAME_LENGTH",
  "MAX_CI_VARIABLE_KEY_LENGTH",
] as const;

function backendNumber(source: string, name: string): number {
  const match = source.match(new RegExp(`int\\s+${name}\\s*=\\s*(\\d+)`));
  if (!match) {
    throw new Error(`Missing backend constant ${name}`);
  }
  return Number(match[1]);
}

function backendString(source: string, name: string): string {
  const match = source.match(new RegExp(`String\\s+${name}\\s*=\\s*"([^"]*)"`));
  if (!match) {
    throw new Error(`Missing backend constant ${name}`);
  }
  return match[1]!;
}

describe("validation contract mirrors backend", () => {
  it("length limits agree", () => {
    const frontend = core as Record<string, unknown>;
    for (const name of LIMIT_NAMES) {
      expect(Number(frontend[name]), name).toBe(backendNumber(FIELD_LIMITS, name));
    }
  });

  it("gitea bot length limits agree", () => {
    expect(MAX_GITEA_BOT_USERNAME_PREFIX_LENGTH).toBe(backendNumber(GIT_INSTANCE_CONFIG, "MAX_USERNAME_PREFIX_LENGTH"));
    expect(MAX_GITEA_BOT_EMAIL_SUFFIX_LENGTH).toBe(backendNumber(GIT_INSTANCE_CONFIG, "MAX_EMAIL_SUFFIX_LENGTH"));
  });

  it("name symbols agree", () => {
    expect(core.NAME_SYMBOLS).toBe(backendString(VALIDATE_UTILS, "NAME_SYMBOLS"));
  });
});

describe("validation text rules", () => {
  it("slug validates the submitted value without implicit trimming", () => {
    expect(core.verifySlug("abc")).toBeUndefined();
    expect(core.verifySlug("a-b")).toBeUndefined();
    expect(core.verifySlug(" abc ")).toBeDefined();
    expect(core.isSlug("a-b")).toBe(true);
    expect(core.isSlug("a--b")).toBe(false);
  });

  it("slugify trims the trailing hyphen left by length truncation", () => {
    expect(core.slugify(`${"a".repeat(core.MAX_SLUG_LENGTH - 1)} ${"b".repeat(10)}`)).toBe(
      "a".repeat(core.MAX_SLUG_LENGTH - 1),
    );
  });

  it("gitRef rejects a full commit id only, mirroring the backend validator", () => {
    expect(core.verifyGitRef("a".repeat(40))).toBeDefined();
    expect(core.verifyGitRef("A".repeat(64))).toBeDefined();
    expect(core.verifyGitRef("refs/heads/main")).toBeUndefined();
    expect(core.verifyGitRef("feature/bad name")).toBeUndefined();
  });
});
