/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
// @vitest-environment node
// A queued write that reads live props at execution time sends an old write to the newly selected entity.
// The target id must be captured into the mutation payload when the action is enqueued.
import { describe, expect, it } from "vitest";

import { readSource, relPath, SRC, walkSource } from "./scan";

const KNOWN_DRAWERS = [
  "views/admin/components/AdminSpaceMembersDrawer.vue",
  "views/admin/components/AdminProjectMembersDrawer.vue",
];
const DRAWERS = walkSource({ include: /\.vue$/ })
  .map(file => relPath(file))
  .filter(rel => {
    const code = readSource(`${SRC}/${rel}`);
    return (
      /useMutation(?:<[^()]*>)?\s*\(/.test(code)
      && /defineProps\s*</.test(code)
      && /watch\s*\(\s*\(\)\s*=>\s*props\.(?:spaceId|projectId)/.test(code)
    );
  });

describe("queued write guardrails", () => {
  it("scan finds both shared drawers", () => {
    for (const rel of KNOWN_DRAWERS) {
      expect(DRAWERS, `${rel} 未被目标切换扫描发现`).toContain(rel);
    }
    const fixture = "remove({ projectId: props.projectId, row })";
    const args = /remove\(\{([^}]*)\}/.exec(fixture)?.[1] ?? "";
    expect(args).toMatch(/(?:spaceId|projectId)\s*:\s*props\./);
  });

  it("member writes do not read props in mutator", () => {
    for (const rel of DRAWERS) {
      const code = readSource(`${SRC}/${rel}`);
      for (const api of ["patchMembers", "update", "remove", "batchRemove"]) {
        const calls = [...code.matchAll(new RegExp(`${api}\\(\\{([^}]*)\\}`, "g"))];
        for (const call of calls) {
          const args = call[1]!;
          expect(args, `${rel} → ${api} 仍在 mutator 内读动态 props`).not.toMatch(
            /(?:spaceId|projectId)\s*:\s*props\./,
          );
        }
      }
    }
  });

  it("shared drawers keep both payload and props patterns", () => {
    for (const rel of KNOWN_DRAWERS) {
      const code = readSource(`${SRC}/${rel}`);
      expect(code).toMatch(/(?:spaceId|projectId)\s*:\s*v\./);
      expect(code).toMatch(/(?:spaceId|projectId)\s*:\s*props\.(?:spaceId|projectId)/);
    }
  });
});
