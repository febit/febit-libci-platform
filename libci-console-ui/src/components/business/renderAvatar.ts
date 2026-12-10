/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { VNode } from "vue";
import { h } from "vue";
import type { AvatarKind } from "@/api/schema/avatar";
import AvatarView from "@/components/business/AvatarView.vue";
import { hasAvatar } from "@/api/avatar-resource";

export interface AvatarRef {
  kind: AvatarKind;
  id: number;
  version?: number;
}

export interface RenderAvatarOptions {
  size?: number;
  round?: boolean;
  radius?: number;
  name?: string | null;
  avatar?: string | null;
  avatarRef?: AvatarRef | null;
  bordered?: boolean;
  lazy?: boolean;
}

export function renderAvatar(opts: RenderAvatarOptions): VNode {
  const ref = opts.avatarRef;
  const has = hasAvatar(ref?.version) && ref != null;
  return h(AvatarView, {
    kind: ref?.kind,
    id: ref?.id,
    version: ref?.version,
    avatar: has ? undefined : opts.avatar || undefined,
    name: opts.name ?? "",
    size: opts.size ?? 24,
    round: opts.round ?? false,
    radius: opts.radius,
    bordered: opts.bordered,
    lazy: opts.lazy,
  });
}
