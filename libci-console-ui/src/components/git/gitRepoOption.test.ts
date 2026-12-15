/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { VNode, VNodeArrayChildren } from "vue";
import type { GitRepoBrief } from "@/api/schema";
import { describe, expect, it } from "vitest";
import { renderBrandIcon, renderRepoLabel } from "@/components/git/gitRepoOption";
import { ENUMS } from "@/components/meta/enums";

function repo(partial: Partial<GitRepoBrief> = {}): GitRepoBrief {
  return {
    id: 10001,
    name: "web-api",
    path: "acme/web-api",
    instance: { id: 20001, name: "Gitea 自建", kind: "GITEA_CE" },
    ...partial,
  } as GitRepoBrief;
}

function kids(vnode: VNode): VNode[] {
  return (vnode.children as VNodeArrayChildren)
    .map(c => c)
    .filter((c): c is VNode => typeof c === "object" && c !== null && !Array.isArray(c));
}

function text(vnode: VNode): string {
  return typeof vnode.children === "string" ? vnode.children : "";
}

describe("components/git/gitRepoOption", () => {
  describe("renderBrandIcon", () => {
    it("uses brand icon and color by kind", () => {
      const github = ENUMS.gitInstanceKind.GITHUB;
      const vnode = renderBrandIcon("GITHUB");

      expect(vnode.type).toBe(github.icon);
      expect(vnode.props?.color).toBe(github.iconColor);
      expect(vnode.props?.width).toBe(20);
      expect(vnode.props?.height).toBe(20);
    });

    it("unknown kind -> falls back to OTHERS, no empty icon", () => {
      const others = ENUMS.gitInstanceKind.OTHERS;
      const vnode = renderBrandIcon("NOT_A_KIND" as never);

      expect(vnode.type).toBe(others.icon);
      expect(vnode.props?.color).toBe(others.iconColor);
    });
  });

  describe("renderRepoLabel", () => {
    it("matched repo -> shows icon, name, and meta", () => {
      const vnode = renderRepoLabel([repo()], { value: 10001 }) as VNode;
      expect(vnode.props?.class).toBe("libci-pop-node");

      const [iconSpan, bodySpan] = kids(vnode);
      expect(iconSpan!.props?.class).toBe("libci-pop-node__icon");
      expect(kids(iconSpan!)[0]!.type).toBe(ENUMS.gitInstanceKind.GITEA_CE.icon);

      const [nameSpan, metaSpan] = kids(bodySpan!);
      expect(nameSpan!.props?.class).toBe("libci-pop-node__name");
      expect(text(nameSpan!)).toBe("web-api");
      expect(text(metaSpan!)).toBe("Gitea 自建 · acme/web-api");
    });

    it("unmatched repo -> falls back to option.label", () => {
      expect(renderRepoLabel([repo()], { value: "missing", label: "fallback" })).toBe("fallback");
      expect(renderRepoLabel([], { value: 10001, label: "fallback" })).toBe("fallback");
    });

    it("no instance -> brand icon falls back to OTHERS, meta keeps path only", () => {
      const vnode = renderRepoLabel([repo({ instance: null })], { value: 10001 }) as VNode;
      const [iconSpan, bodySpan] = kids(vnode);

      expect(kids(iconSpan!)[0]!.type).toBe(ENUMS.gitInstanceKind.OTHERS.icon);
      expect(text(kids(bodySpan!)[1]!)).toBe("acme/web-api");
    });

    it("empty instance name and path -> no meta node", () => {
      const vnode = renderRepoLabel([repo({ instance: undefined, path: "" })], { value: 10001 }) as VNode;
      const bodySpan = kids(vnode)[1]!;

      expect(kids(bodySpan)).toHaveLength(1);
    });
  });
});
