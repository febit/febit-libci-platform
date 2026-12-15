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

describe("router contract guardrails", () => {
  it("scan parses both route lists", () => {
    expect(routeNamesOf(routerIndex).size).toBeGreaterThan(10);
    expect(typedNamesOf(typedRouter).size).toBeGreaterThan(10);
  });

  it("every named route is in typed-router.d.ts", () => {
    const missing = [...routeNamesOf(routerIndex)].filter(name => !typedNamesOf(typedRouter).has(name));
    expect(missing, `typed-router.d.ts 漏登的路由名：\n${missing.join("\n")}`).toEqual([]);
  });

  it("login path literal only in navigation.ts", () => {
    expect(routerIndex).toContain("path: SIGN_IN_PREFIX");
    expect(routerIndex).not.toContain('path: "/-/sign-in"');
  });

  it("project prefix literal only in projectRoutes.ts", () => {
    const guardrail = routerIndex.slice(routerIndex.indexOf("function leaveInactiveScopes"));
    expect(guardrail).not.toContain('"/projects/"');
    expect(guardrail).toContain("PROJECT_BASE");
  });

  it("admin root path declared once", () => {
    expect(routerIndex).toContain('export const ADMIN_BASE = "/admin"');
    expect(routerIndex.match(/"\/admin"/g)?.length).toBe(1);
    expect(routerIndex).toContain("to.path !== ADMIN_BASE");
  });

  it("project path param literal only in projectRoutes.ts", () => {
    expect(routerIndex).toContain(":${" + "PROJECT_FULL_PATH_PARAM}");
    for (const rel of ["composables/useProjectScope.ts", "views/project/ProjectSettings.vue"]) {
      expect(readSource(`${SRC}/${rel}`)).not.toContain("route.params.fullPath");
    }
  });

  it("query-only navigation includes path", () => {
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

  it("legacy redirects do not use named targets", () => {
    expect(routerIndex).not.toMatch(/redirect:\s*to\s*=>\s*\(\s*\{\s*name:/);
  });

  it("oauth callback bypasses login gate", () => {
    expect(routerIndex.match(/meta: \{ anonymous: true \}/g)?.length).toBe(2);
    expect(routerIndex).toContain("to.meta.anonymous");
    expect(routerIndex).toContain("auth.persistEnabled = false");
    expect(routerIndex).toContain("await settleSession(auth);");
  });

  it("admin routes are in AdminAreaLayout navGroups", () => {
    const adminRoutes = [...routeNamesOf(routerIndex)].filter(name => name.startsWith("admin-"));
    expect(adminRoutes.length).toBeGreaterThan(10);
    const registered = new Set([...adminLayout.matchAll(/\bname:\s*"([a-z][\w-]*)"/g)].map(m => m[1]!));
    const missing = adminRoutes.filter(name => !registered.has(name));
    expect(missing, `AdminAreaLayout 漏登的路由名：\n${missing.join("\n")}`).toEqual([]);
  });

  it("project routes are in ProjectHomeLayout", () => {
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
