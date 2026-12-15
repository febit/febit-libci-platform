/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import { describe, expect, it } from "vitest";

import {
  adminCode,
  dirtySaveDecision,
  filterByPermission,
  higherPermissionDecision,
  memberCode,
  roleToCode,
  toMemberCodes,
  toProjMemberCodes,
} from "@/domain/permission";
import { ProjScope } from "@/domain/project-scopes";

describe("domain/permission", () => {
  describe("higherPermissionDecision", () => {
    it("returns true when allowed, reason when denied", () => {
      expect(higherPermissionDecision(true, "deny")).toBe(true);
      expect(higherPermissionDecision(false, "deny")).toBe("deny");
    });
  });

  describe("dirtySaveDecision", () => {
    it("permission wins: deny not overridden by dirty", () => {
      expect(dirtySaveDecision("deny", true, "no changes")).toBe("deny");
      expect(dirtySaveDecision(false, true, "no changes")).toBe(false);
    });

    it("with permission: dirty allows save, otherwise returns no-changes reason", () => {
      expect(dirtySaveDecision(true, true, "no changes")).toBe(true);
      expect(dirtySaveDecision(true, false, "no changes")).toBe("no changes");
    });
  });

  describe("memberCode", () => {
    it("lowercases whole string", () => {
      expect(memberCode("PROJECT:VIEW")).toBe("project:view");
    });
    it("keeps already-lowercase string", () => {
      expect(memberCode("project:view")).toBe("project:view");
    });
  });

  describe("adminCode", () => {
    it("lowercases whole string", () => {
      expect(adminCode("ACCESS:MANAGE")).toBe("access:manage");
    });
  });

  describe("toMemberCodes", () => {
    it("adds perm: prefix when missing and lowercases", () => {
      expect(toMemberCodes(["PROJECT:VIEW"])).toEqual(["perm:project:view"]);
    });
    it("existing perm: prefix is lowercased, not duplicated", () => {
      expect(toMemberCodes(["perm:x"])).toEqual(["perm:x"]);
    });
    it("handles mixed items one by one", () => {
      expect(toMemberCodes(["a", "perm:b"])).toEqual(["perm:a", "perm:b"]);
    });
  });

  describe("toProjMemberCodes", () => {
    it("value-only PROJECT case has no module segment", () => {
      expect(toProjMemberCodes([{ module: "PROJECT", value: "VIEW" }])).toEqual(["project:this:view"]);
    });
    it("non-PROJECT module: lowercases module and value", () => {
      expect(toProjMemberCodes([{ module: "GIT_REPO", value: "MANAGE_INTEGRATION" }])).toEqual([
        "project:this:git_repo:manage_integration",
      ]);
    });
    it("module lowercased before joining", () => {
      expect(toProjMemberCodes([{ module: "GIT_REPO", value: "Manage_Integration" }])).toEqual([
        "project:this:git_repo:manage_integration",
      ]);
    });
  });

  describe("roleToCode", () => {
    it("generates project:this:role:<lowercased role>", () => {
      expect(roleToCode("OWNER")).toBe("project:this:role:owner");
    });

    it("matches ProjScope role codes", () => {
      expect(roleToCode("viewer")).toBe(ProjScope.RoleViewer);
      expect(roleToCode("developer")).toBe(ProjScope.RoleDeveloper);
      expect(roleToCode("maintainer")).toBe(ProjScope.RoleMaintainer);
      expect(roleToCode("owner")).toBe(ProjScope.RoleOwner);
    });
  });

  describe("filterByPermission", () => {
    const items = [
      { id: 1, code: "a" },
      { id: 2, code: "b" },
      { id: 3, code: "c" },
    ];
    it("filters by can when getCode matches", () => {
      expect(
        filterByPermission(
          items,
          it => it.code,
          c => c === "a",
        ),
      ).toEqual([{ id: 1, code: "a" }]);
    });
    it("can predicate accepts multiple items", () => {
      expect(
        filterByPermission(
          items,
          it => it.code,
          c => ["a", "c"].includes(c),
        ),
      ).toEqual([
        { id: 1, code: "a" },
        { id: 3, code: "c" },
      ]);
    });
    it("getCode array: keeps if any matches", () => {
      expect(
        filterByPermission(
          items,
          it => [it.code],
          c => c === "a",
        ),
      ).toEqual([{ id: 1, code: "a" }]);
    });
    it("getCode undefined -> keeps all", () => {
      expect(
        filterByPermission(
          items,
          () => undefined,
          () => false,
        ),
      ).toEqual(items);
    });
  });

  describe("extra cases", () => {
    describe("memberCode", () => {
      it("keeps digits and underscores, only lowercases", () => {
        expect(memberCode("Project:123_VIEW")).toBe("project:123_view");
      });
      it("empty string stays empty", () => {
        expect(memberCode("")).toBe("");
      });
    });

    describe("adminCode", () => {
      it("keeps already-lowercase string", () => {
        expect(adminCode("access:manage")).toBe("access:manage");
      });
    });

    describe("toMemberCodes", () => {
      it("empty array returns empty", () => {
        expect(toMemberCodes([])).toEqual([]);
      });
      it("empty string element gets perm: prefix", () => {
        expect(toMemberCodes([""])).toEqual(["perm:"]);
      });
      it("prefix check is case-sensitive: only lowercase perm: avoids duplication", () => {
        expect(toMemberCodes(["PERM:X"])).toEqual(["perm:perm:x"]);
      });
      it("existing perm: prefix stays idempotent", () => {
        expect(toMemberCodes(["perm:a"])).toEqual(["perm:a"]);
      });
    });

    describe("toProjMemberCodes", () => {
      it("empty array returns empty", () => {
        expect(toProjMemberCodes([])).toEqual([]);
      });
      it("maps multiple entries one by one", () => {
        expect(
          toProjMemberCodes([
            { module: "PROJECT", value: "VIEW" },
            { module: "GIT_REPO", value: "MANAGE" },
          ]),
        ).toEqual(["project:this:view", "project:this:git_repo:manage"]);
      });
      it("skips entries missing module", () => {
        expect(toProjMemberCodes([{ module: undefined, value: "VIEW" }])).toEqual([]);
      });
      it("keeps lowercase value", () => {
        expect(toProjMemberCodes([{ module: "GIT_REPO", value: "manage_integration" }])).toEqual([
          "project:this:git_repo:manage_integration",
        ]);
      });
    });

    describe("roleToCode", () => {
      it("keeps lowercase role", () => {
        expect(roleToCode("owner")).toBe("project:this:role:owner");
      });
      it("lowercases uppercase role", () => {
        expect(roleToCode("MAINTAINER")).toBe("project:this:role:maintainer");
      });
    });

    describe("filterByPermission edge cases", () => {
      const items = [
        { id: 1, code: "a" },
        { id: 2, code: "b" },
      ];
      it("getCode array: keeps if any matches (OR)", () => {
        expect(
          filterByPermission(
            items,
            it => [it.code, "z"],
            c => c === "a",
          ),
        ).toEqual([{ id: 1, code: "a" }]);
      });
      it("no can match -> empty array", () => {
        expect(
          filterByPermission(
            items,
            it => it.code,
            () => false,
          ),
        ).toEqual([]);
      });
      it("all can match -> keeps all", () => {
        expect(
          filterByPermission(
            items,
            it => it.code,
            () => true,
          ),
        ).toEqual(items);
      });
      it("empty items returns empty", () => {
        expect(
          filterByPermission(
            [] as { id: number; code: string }[],
            it => it.code,
            () => true,
          ),
        ).toEqual([]);
      });
      it("mixed undefined and unmatched getCode: keeps undefined, filters unmatched", () => {
        const mixed: { id: number; code?: string }[] = [{ id: 1 }, { id: 2, code: "z" }];
        expect(
          filterByPermission(
            mixed,
            it => it.code,
            c => c === "a",
          ),
        ).toEqual([{ id: 1 }]);
      });
    });
  });
});
