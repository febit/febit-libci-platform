/*
 * Copyright 2026-present febit.org (support@febit.org)
 * SPDX-License-Identifier: Apache-2.0
 */
// The backend rejects over-limit pin writes with 400 while the frontend guards locally; a silent mismatch leaves one
// side admitting a pin the other refuses. Assert both sides read the same numbers.
import { readFileSync } from "node:fs";
import { join } from "node:path";
import { describe, expect, it } from "vitest";

import { PIN_LIMIT } from "@/stores/pins";
import { PROJECT_GIT_REPO_PIN_LIMIT } from "@/stores/projectGitRepoPins";

const PIN_SERVICE = join(
  import.meta.dirname,
  "../../../libci-console/src/main/java/org/febit/libci/platform/console/service/PinService.java",
);

function backendLimit(name: string): number {
  const source = readFileSync(PIN_SERVICE, "utf8");
  const match = source.match(new RegExp(`int\\s+${name}\\s*=\\s*(\\d+)`));
  if (!match) {
    throw new Error(`Missing backend constant ${name} in ${PIN_SERVICE}`);
  }
  return Number(match[1]);
}

describe("pin limits agree across front and backend", () => {
  it("dashboard project pins", () => {
    expect(PIN_LIMIT).toBe(backendLimit("MAX_PROJECT_PIN_SIZE"));
  });

  it("project git repo pins", () => {
    expect(PROJECT_GIT_REPO_PIN_LIMIT).toBe(backendLimit("MAX_PROJECT_GIT_REPO_PIN_SIZE"));
  });
});
