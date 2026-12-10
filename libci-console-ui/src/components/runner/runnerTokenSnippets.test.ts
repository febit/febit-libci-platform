/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { describe, expect, it } from "vitest";
import { buildRegisterCommand, buildTomlSnippet, rfc3339 } from "./runnerTokenSnippets";

const TOKEN = {
  id: 12,
  token: "glrt-abc.def.ghi",
  tokenObtainedAt: "2026-11-05T10:00:00.000Z",
  tokenExpiresAt: "2027-11-05T10:00:00.000Z",
};

describe("runner token snippets", () => {
  it("builds the full non-interactive register command", () => {
    const cmd = buildRegisterCommand({ token: TOKEN, runnerName: "ci-docker", origin: "https://ci.example.com" });

    expect(cmd).toContain("gitlab-runner register --non-interactive");
    expect(cmd).toContain("--url https://ci.example.com");
    expect(cmd).toContain("--token glrt-abc.def.ghi");
    expect(cmd).toContain("--name ci-docker");
    expect(cmd).toContain("--executor docker");
    expect(cmd).toContain("--docker-image alpine:3.20");
    // Shell line continuation between flags, not one long line.
    expect(cmd).toContain(" \\\n");
  });

  it("falls back to a placeholder name when none is given", () => {
    expect(buildRegisterCommand({ token: TOKEN, origin: "https://ci.example.com" })).toContain("--name runner");
    expect(buildRegisterCommand({ token: TOKEN, runnerName: "  ", origin: "https://ci.example.com" })).toContain(
      "--name runner",
    );
  });

  it("builds a toml block with both timestamps", () => {
    const toml = buildTomlSnippet({ token: TOKEN, runnerName: "ci-docker", origin: "https://ci.example.com" });

    expect(toml).toContain("[[runners]]");
    expect(toml).toContain("  id = 12");
    expect(toml).toContain('  name = "ci-docker"');
    expect(toml).toContain('  url = "https://ci.example.com"');
    expect(toml).toContain('  token = "glrt-abc.def.ghi"');
    // Both timestamps are mandatory: token_expires_at alone makes the runner renew in a loop.
    expect(toml).toContain("  token_obtained_at = 2026-11-05T10:00:00Z");
    expect(toml).toContain("  token_expires_at = 2027-11-05T10:00:00Z");
    expect(toml).toContain('  executor = "docker"');
    expect(toml).toContain('    image = "alpine:3.20"');
  });

  it("formats timestamps as RFC3339 without milliseconds", () => {
    expect(rfc3339("2026-11-05T10:00:00.123Z")).toBe("2026-11-05T10:00:00Z");
    expect(rfc3339(undefined)).toBe("");
    expect(rfc3339("not-a-date")).toBe("");
  });
});
