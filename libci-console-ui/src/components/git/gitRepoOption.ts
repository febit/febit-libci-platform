/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { CSSProperties, VNode } from "vue";
import { h } from "vue";
import type { GitInstanceKind, GitRepoLiteVO } from "@/api/schema";
import { gitInstanceKindMeta } from "@/components/meta/enums";

interface RepoOptionLike {
  value?: string | number;
  label?: unknown;
}

export function renderBrandIcon(kind?: GitInstanceKind | null, size = 20, style?: CSSProperties): VNode {
  const item = gitInstanceKindMeta(kind);
  return h(item.icon, {
    width: size,
    height: size,
    color: item.iconColor,
    style: { flexShrink: "0", ...style },
  });
}

export function renderRepoLabel(repos: GitRepoLiteVO[], option: RepoOptionLike): VNode | string {
  const repo = repos.find(r => option.value != null && String(r.id) === String(option.value));
  if (!repo) {
    return option.label as string;
  }
  const meta = [repo.instance?.name, repo.path].filter(Boolean).join(" · ");
  return h("div", { class: "libci-pop-node" }, [
    h("span", { class: "libci-pop-node__icon" }, [renderBrandIcon(repo.instance?.kind)]),
    h("span", { class: "libci-pop-node__body" }, [
      h("span", { class: "libci-pop-node__name" }, repo.name ?? repo.path),
      meta ? h("span", { class: "libci-pop-node__meta" }, meta) : null,
    ]),
  ]);
}
