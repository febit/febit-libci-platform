/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
// @vitest-environment node
// The avatar read URL and write endpoints must share one path constant, or a rename silently breaks uploads.
import { describe, expect, it } from "vitest";
import { readSource, relPath, walkSource } from "./scan";

describe("avatar path guardrails", () => {
  const files = walkSource({ include: /\.ts$/ });

  function sourceOf(rel: string): string {
    const file = files.find(candidate => relPath(candidate) === rel);
    expect(file, rel).toBeDefined();
    return readSource(file!);
  }

  it("scan covers avatar path constant and all endpoints", () => {
    for (const rel of ["api/avatarPaths.ts", "api/avatar-endpoints.ts", "api/project.ts", "api/space.ts"]) {
      expect(
        files.some(file => relPath(file) === rel),
        rel,
      ).toBe(true);
    }
  });

  it("project and space avatar endpoints use shared constants", () => {
    const cases = [
      { rel: "api/project.ts", constant: "PROJECT_AVATAR_PATH", literal: "/projects/{id}/avatar" },
      { rel: "api/space.ts", constant: "PROJECT_SPACE_AVATAR_PATH", literal: "/project-spaces/{id}/avatar" },
    ];
    for (const { rel, constant, literal } of cases) {
      const source = sourceOf(rel);
      expect(source, rel).toContain(`import { ${constant} } from "@/api/avatarPaths"`);
      expect(source.match(new RegExp(`url:\\s*${constant}`, "g")), rel).toHaveLength(2);
      expect(source, rel).not.toContain(`"${literal}"`);
    }
  });
});
