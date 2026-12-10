/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { RunnerScope } from "@/api/schema";
import { describe, expect, it } from "vitest";
import { runnerLockedHint } from "@/components/meta/runner";

describe("runnerLockedHint", () => {
  it("maps each scope to its hint key", () => {
    expect(runnerLockedHint("SYSTEM")).toBe("entity.runner.props.lockedHintSystem.hint");
    expect(runnerLockedHint("GIT_REPO")).toBe("entity.runner.props.lockedHintGitRepo.hint");
    expect(runnerLockedHint("PROJECT")).toBe("entity.runner.props.lockedHintProject.hint");
  });

  it("falls back to project hint for unknown scopes", () => {
    expect(runnerLockedHint("UNKNOWN" as RunnerScope)).toBe("entity.runner.props.lockedHintProject.hint");
  });
});
