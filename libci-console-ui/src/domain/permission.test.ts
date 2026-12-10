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
    it("允许时返回 true，拒绝时返回提示", () => {
      expect(higherPermissionDecision(true, "deny")).toBe(true);
      expect(higherPermissionDecision(false, "deny")).toBe("deny");
    });
  });

  describe("dirtySaveDecision", () => {
    it("权限优先：拒绝态不被 dirty 覆盖", () => {
      expect(dirtySaveDecision("deny", true, "no changes")).toBe("deny");
      expect(dirtySaveDecision(false, true, "no changes")).toBe(false);
    });

    it("有权限时：dirty 才放行，否则返回未变更提示", () => {
      expect(dirtySaveDecision(true, true, "no changes")).toBe(true);
      expect(dirtySaveDecision(true, false, "no changes")).toBe("no changes");
    });
  });

  describe("memberCode", () => {
    it("整体小写化字符串", () => {
      expect(memberCode("PROJECT:VIEW")).toBe("project:view");
    });
    it("已小写保持不变", () => {
      expect(memberCode("project:view")).toBe("project:view");
    });
  });

  describe("adminCode", () => {
    it("整体小写化字符串", () => {
      expect(adminCode("ACCESS:MANAGE")).toBe("access:manage");
    });
  });

  describe("toMemberCodes", () => {
    it("缺省前缀自动补 perm: 并小写", () => {
      expect(toMemberCodes(["PROJECT:VIEW"])).toEqual(["perm:project:view"]);
    });
    it("已带 perm: 前缀直接小写不重复", () => {
      expect(toMemberCodes(["perm:x"])).toEqual(["perm:x"]);
    });
    it("混合项逐项处理", () => {
      expect(toMemberCodes(["a", "perm:b"])).toEqual(["perm:a", "perm:b"]);
    });
  });

  describe("toProjMemberCodes", () => {
    it("pROJECT 模块特判：仅 value（无 module 段）", () => {
      expect(toProjMemberCodes([{ module: "PROJECT", value: "VIEW" }])).toEqual(["project:this:view"]);
    });
    it("非 PROJECT 模块：小写 module + 小写 value", () => {
      expect(toProjMemberCodes([{ module: "GIT_REPO", value: "MANAGE_INTEGRATION" }])).toEqual([
        "project:this:git_repo:manage_integration",
      ]);
    });
    it("module 大小写归一后参与拼接", () => {
      expect(toProjMemberCodes([{ module: "GIT_REPO", value: "Manage_Integration" }])).toEqual([
        "project:this:git_repo:manage_integration",
      ]);
    });
  });

  describe("roleToCode", () => {
    it("生成 project:this:role:<role小写>", () => {
      expect(roleToCode("OWNER")).toBe("project:this:role:owner");
    });

    it("与 ProjScope 的角色项同形，避免两处漂移", () => {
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
    it("getCode 命中时按 can 过滤", () => {
      expect(
        filterByPermission(
          items,
          it => it.code,
          c => c === "a",
        ),
      ).toEqual([{ id: 1, code: "a" }]);
    });
    it("can 谓词接受多项", () => {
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
    it("getCode 返回数组：任一命中即保留", () => {
      expect(
        filterByPermission(
          items,
          it => [it.code],
          c => c === "a",
        ),
      ).toEqual([{ id: 1, code: "a" }]);
    });
    it("getCode 返回 undefined → 全部保留（无权限约束）", () => {
      expect(
        filterByPermission(
          items,
          () => undefined,
          () => false,
        ),
      ).toEqual(items);
    });
  });

  describe("扩展场景", () => {
    describe("memberCode", () => {
      it("保留数字与下划线，仅做小写化", () => {
        expect(memberCode("Project:123_VIEW")).toBe("project:123_view");
      });
      it("空字符串保持为空", () => {
        expect(memberCode("")).toBe("");
      });
    });

    describe("adminCode", () => {
      it("已小写保持不变", () => {
        expect(adminCode("access:manage")).toBe("access:manage");
      });
    });

    describe("toMemberCodes", () => {
      it("空数组返回空", () => {
        expect(toMemberCodes([])).toEqual([]);
      });
      it("空字符串元素补 perm: 前缀", () => {
        expect(toMemberCodes([""])).toEqual(["perm:"]);
      });
      it("前缀检测大小写敏感：仅小写 perm: 不重复补前缀", () => {
        expect(toMemberCodes(["PERM:X"])).toEqual(["perm:perm:x"]);
      });
      it("已带 perm: 前缀保持幂等", () => {
        expect(toMemberCodes(["perm:a"])).toEqual(["perm:a"]);
      });
    });

    describe("toProjMemberCodes", () => {
      it("空数组返回空", () => {
        expect(toProjMemberCodes([])).toEqual([]);
      });
      it("多条目逐项映射", () => {
        expect(
          toProjMemberCodes([
            { module: "PROJECT", value: "VIEW" },
            { module: "GIT_REPO", value: "MANAGE" },
          ]),
        ).toEqual(["project:this:view", "project:this:git_repo:manage"]);
      });
      it("module 缺失时跳过该条，不生成无法命中的双冒号码", () => {
        expect(toProjMemberCodes([{ module: undefined, value: "VIEW" }])).toEqual([]);
      });
      it("value 已小写保持小写", () => {
        expect(toProjMemberCodes([{ module: "GIT_REPO", value: "manage_integration" }])).toEqual([
          "project:this:git_repo:manage_integration",
        ]);
      });
    });

    describe("roleToCode", () => {
      it("role 已小写时保持", () => {
        expect(roleToCode("owner")).toBe("project:this:role:owner");
      });
      it("role 大写被小写化", () => {
        expect(roleToCode("MAINTAINER")).toBe("project:this:role:maintainer");
      });
    });

    describe("filterByPermission 边界", () => {
      const items = [
        { id: 1, code: "a" },
        { id: 2, code: "b" },
      ];
      it("getCode 返回多项数组：任一命中即保留（OR 语义）", () => {
        expect(
          filterByPermission(
            items,
            it => [it.code, "z"],
            c => c === "a",
          ),
        ).toEqual([{ id: 1, code: "a" }]);
      });
      it("can 全部不匹配 → 空数组", () => {
        expect(
          filterByPermission(
            items,
            it => it.code,
            () => false,
          ),
        ).toEqual([]);
      });
      it("can 全部匹配 → 全保留", () => {
        expect(
          filterByPermission(
            items,
            it => it.code,
            () => true,
          ),
        ).toEqual(items);
      });
      it("空 items 返回空", () => {
        expect(
          filterByPermission(
            [] as { id: number; code: string }[],
            it => it.code,
            () => true,
          ),
        ).toEqual([]);
      });
      it("getCode 混合 undefined 与未命中值：undefined 视为无约束保留，未命中项被筛除", () => {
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
