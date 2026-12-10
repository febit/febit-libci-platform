/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { VNode } from "vue";
import { h } from "vue";
import type { ActorType } from "@/api/schema";
import { NPopover, NTag } from "naive-ui";
import { renderAvatar } from "@/components/business/renderAvatar";
import { actorIdOf } from "@/domain/actor";
import { actorTypeBadgeOf } from "@/components/meta/actor";
import i18n from "@/shared/i18n";

const t = i18n.global.t;

export interface ActorCellRow {
  actorName?: string | null;
  actorType?: ActorType | null;
  actorRef?: string | null;
}

export interface ActorCellOptions {
  size?: number;
  /** Render the account id in a hover popover when the actor is an account. */
  popover?: boolean;
}

const ACCOUNT_TYPES = new Set<ActorType>(["USER", "BOT"]);

/**
 * Actor cell for an activity / audit row. Renders the resolved `actorName` plus an `actor_type` badge, and—when the
 * actor is an account—a hover popover showing the numeric account id parsed from `actorRef`.
 */
export function renderActorCell(row: ActorCellRow, opts: ActorCellOptions = {}): VNode {
  const name = row.actorName ?? t("entity.projectActivity.props.unknown.label");
  const badgeOf = actorTypeBadgeOf(row.actorType);
  const badge = badgeOf
    ? h(
        NTag,
        { size: "small", type: "default", bordered: false, class: "libci-stream-actor-tag" },
        { default: () => t(badgeOf.labelKey) },
      )
    : null;
  const cell = h("div", { class: "libci-stream-actor-cell" }, [
    renderAvatar({ size: opts.size ?? 24, round: true, name, avatar: null }),
    h("span", { class: "libci-stream-actor", title: name }, name),
    badge,
  ]);
  if (!opts.popover || !row.actorType || !ACCOUNT_TYPES.has(row.actorType) || actorIdOf(row.actorRef) == null) {
    return cell;
  }
  return h(
    NPopover,
    { trigger: "hover", placement: "right", delay: 250, duration: 200 },
    {
      trigger: () => cell,
      default: () =>
        h("div", { class: "libci-activity-actor-pop" }, [
          h("div", { class: "libci-activity-actor-pop__name" }, name),
          h(
            "div",
            { class: "libci-activity-actor-pop__id" },
            `${t("entity.projectActivity.props.actorId.label")}: ${actorIdOf(row.actorRef)}`,
          ),
        ]),
    },
  );
}
