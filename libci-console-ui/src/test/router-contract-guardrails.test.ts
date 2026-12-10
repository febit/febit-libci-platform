/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
// @vitest-environment node
// Route names and the project URL contract are mirrored in handwritten maps. A missing entry or a hardcoded
// duplicate compiles cleanly but silently breaks navigation, sidebar highlighting or scope teardown.
import { describe, expect, it } from "vitest";

import { eachNode, parseScript, readSource, relPath, scriptOf, SRC, walkSource } from "./scan";

const routerIndex = readSource(`${SRC}/router/index.ts`);
const typedRouter = readSource(`${SRC}/router/typed-router.d.ts`);
const adminLayout = readSource(`${SRC}/layouts/AdminAreaLayout.vue`);
const projectLayout = readSource(`${SRC}/layouts/ProjectHomeLayout.vue`);

function routeNamesOf(source: string): Set<string> {
  return new Set([...source.matchAll(/\bname:\s*"([a-z][\w-]*)"/g)].map(m => m[1]!));
}

function typedNamesOf(source: string): Set<string> {
  return new Set([...source.matchAll(/^\s*"([a-z][\w-]*)"\s*:/gm)].map(m => m[1]!));
}

describe("router 契约护栏", () => {
  it("扫描覆盖率自检：两侧名单均非空（防根路径写错后护栏空转）", () => {
    expect(routeNamesOf(routerIndex).size).toBeGreaterThan(10);
    expect(typedNamesOf(typedRouter).size).toBeGreaterThan(10);
  });

  it("router/index.ts 的每个命名路由都在 typed-router.d.ts 登记", () => {
    const missing = [...routeNamesOf(routerIndex)].filter(name => !typedNamesOf(typedRouter).has(name));
    expect(missing, `typed-router.d.ts 漏登的路由名：\n${missing.join("\n")}`).toEqual([]);
  });

  it("登录路径只有 navigation.ts 一处字面量，路由表引用共享常量", () => {
    expect(routerIndex).toContain("path: SIGN_IN_PREFIX");
    expect(routerIndex).not.toContain('path: "/-/sign-in"');
  });

  it("项目前缀只有 projectRoutes.ts 一处字面量，路由守卫不写死", () => {
    const guardrail = routerIndex.slice(routerIndex.indexOf("function leaveInactiveScopes"));
    expect(guardrail).not.toContain('"/projects/"');
    expect(guardrail).toContain("PROJECT_BASE");
  });

  it("admin 根路径只声明一次，作用域守卫必须引用常量", () => {
    expect(routerIndex).toContain('export const ADMIN_BASE = "/admin"');
    expect(routerIndex.match(/"\/admin"/g)?.length).toBe(1);
    expect(routerIndex).toContain("to.path !== ADMIN_BASE");
  });

  it("项目路径参数名只有 projectRoutes.ts 一处字面量", () => {
    expect(routerIndex).toContain(":${" + "PROJECT_FULL_PATH_PARAM}");
    for (const rel of ["composables/useProjectScope.ts", "views/project/ProjectSettings.vue"]) {
      expect(readSource(`${SRC}/${rel}`)).not.toContain("route.params.fullPath");
    }
  });

  it("query-only 或展开 route 的导航不得省略 path：否则 fullPath 参数会被编码成 %2F", () => {
    const offenders: string[] = [];
    for (const file of walkSource({ include: /\.(?:ts|vue)$/ })) {
      const raw = readSource(file);
      const { code, lineOffset } = scriptOf(file, raw);
      if (!code) {
        continue;
      }
      eachNode(parseScript(code), node => {
        if (node.type !== "CallExpression") {
          return;
        }
        const method = node.callee?.property;
        if (node.callee?.object?.name !== "router" || method?.type !== "Identifier") {
          return;
        }
        if (method.name !== "push" && method.name !== "replace") {
          return;
        }
        const target = node.arguments?.[0];
        if (target?.type !== "ObjectExpression") {
          return;
        }
        const properties = target.properties ?? [];
        const keys = properties.map(property => {
          const key = property.key;
          if (key?.type === "Identifier") {
            return key.name;
          }
          return key?.type === "StringLiteral" ? String(key.value) : "";
        });
        const hasSpread = properties.some(property => property.type === "SpreadElement");
        if ((keys.includes("query") || hasSpread) && !keys.includes("path") && !keys.includes("name")) {
          offenders.push(`${relPath(file)}:${node.loc.start.line + lineOffset}`);
        }
      });
    }
    expect(offenders, `改用显式 path 或 name：\n${offenders.join("\n")}`).toEqual([]);
  });

  it("legacy 重定向不使用命名跳转，避免继承的 fullPath 被编码", () => {
    expect(routerIndex).not.toMatch(/redirect:\s*to\s*=>\s*\(\s*\{\s*name:/);
  });

  it("oauth callback 豁免登录门禁且禁止写回共享登录态，否则新标签页会登出 opener", () => {
    expect(routerIndex.match(/meta: \{ anonymous: true \}/g)?.length).toBe(2);
    expect(routerIndex).toContain("to.meta.anonymous");
    expect(routerIndex).toContain("auth.persistEnabled = false");
    expect(routerIndex).toContain("await settleSession(auth);");
  });

  it("每个 admin 命名路由都在 AdminAreaLayout 的 navGroups 注册", () => {
    const adminRoutes = [...routeNamesOf(routerIndex)].filter(name => name.startsWith("admin-"));
    expect(adminRoutes.length).toBeGreaterThan(10);
    const registered = new Set([...adminLayout.matchAll(/\bname:\s*"([a-z][\w-]*)"/g)].map(m => m[1]!));
    const missing = adminRoutes.filter(name => !registered.has(name));
    expect(missing, `AdminAreaLayout 漏登的路由名：\n${missing.join("\n")}`).toEqual([]);
  });

  it("每个项目主路由都在 ProjectHomeLayout 的导航项或 activeRouteNames 注册", () => {
    const projectRoutes = [...routeNamesOf(routerIndex)].filter(name =>
      [
        "home",
        "jobs",
        "activities",
        "ci-var-namespaces",
        "pipelines",
        "git-repos",
        "ci-variables",
        "members",
        "runners",
        "settings",
      ].includes(name),
    );
    expect(projectRoutes.length).toBeGreaterThan(8);
    const registered = new Set([
      ...[...projectLayout.matchAll(/\bsection:\s*"([^"]*)"/g)].map(m => `project-${m[1]!}`),
      ...[...projectLayout.matchAll(/activeRouteNames:\s*\[([^\]]*)\]/g)].flatMap(m =>
        [...m[1]!.matchAll(/"([^"]+)"/g)].map(inner => inner[1]!),
      ),
    ]);
    registered.add("project-home");
    const missing = projectRoutes.filter(name => !registered.has(`project-${name}`) && !registered.has(name));
    expect(missing, `ProjectHomeLayout 漏登的路由名：\n${missing.join("\n")}`).toEqual([]);
  });
});
