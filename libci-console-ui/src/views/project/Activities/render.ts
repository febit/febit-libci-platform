/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { VNode } from "vue";
import { h } from "vue";
import type { DetailEntry } from "./data";
import { buildDetails, payloadOf, summarySuffix } from "./data";
import type { ProjectActivityVO } from "@/api/schema";
import { severityGutterStyle, verbOf } from "@/components/meta/activity";
import { enumLabel, ENUMS } from "@/components/meta/enums";
import { renderActorCell } from "@/components/business/renderActorCell";
import EnumDisplay from "@/shared/components/enum/EnumDisplay.vue";
import Chip from "@/shared/components/ui/Chip.vue";
import CopyableText from "@/shared/components/ui/CopyableText.vue";
import i18n from "@/shared/i18n";
import { formatDuration } from "@/shared/utils/time";

const t = i18n.global.t;

function dash(): VNode {
  return h("span", {}, "—");
}

function renderEntry(e: DetailEntry): VNode {
  let valueNode: VNode;
  switch (e.kind) {
    case "compare":
    case "visibility": {
      const opts = e.kind === "visibility" ? ENUMS.visibility : undefined;
      const labelOf = (v?: string) => (opts ? enumLabel(opts, v ?? "", "") : (v ?? "")) || "—";
      valueNode = h("span", { class: "libci-activity-detail__compare" }, [
        h("span", { class: "libci-activity-detail__old" }, labelOf(e.from)),
        h("span", { class: "libci-activity-detail__arrow" }, "→"),
        h("span", { class: "libci-activity-detail__new" }, labelOf(e.to)),
      ]);
      break;
    }
    case "roleCompare": {
      const tags = (vs?: string[]) =>
        (vs ?? []).map(v => h(EnumDisplay, { options: ENUMS.projectRole, value: v, size: "small" }));
      valueNode = h("span", { class: "libci-activity-detail__compare" }, [
        h("span", { class: "libci-activity-detail__old libci-activity-detail__tags" }, tags(e.roles?.from)),
        h("span", { class: "libci-activity-detail__arrow" }, "→"),
        h("span", { class: "libci-activity-detail__new libci-activity-detail__tags" }, tags(e.roles?.to)),
      ]);
      break;
    }
    case "tags": {
      const values = e.value as string[];
      valueNode = values.length
        ? h(
            "div",
            { class: "libci-activity-detail__tags" },
            values.map(v => h(EnumDisplay, { options: e.enumOpts ?? {}, value: v, size: "small" })),
          )
        : dash();
      break;
    }
    case "enum":
      valueNode = e.value
        ? h(EnumDisplay, { options: e.enumOpts ?? {}, value: e.value as string, size: "small" })
        : dash();
      break;
    case "duration":
      valueNode = h("span", {}, formatDuration(e.value as number));
      break;
    case "mono":
      valueNode = e.value ? h(CopyableText, { value: String(e.value), mono: true }) : dash();
      break;
    case "link":
      valueNode = e.value
        ? h(
            "a",
            { class: "libci-activity-link", href: e.value as string, target: "_blank", rel: "noopener" },
            t("feat.projectActivities.action.view.label"),
          )
        : dash();
      break;
    case "masked":
      valueNode = e.value
        ? h(
            Chip,
            { size: "small", tone: "warning", bordered: false, round: false },
            t("entity.projectActivity.props.masked.label"),
          )
        : dash();
      break;
    default:
      valueNode = e.value === null || e.value === undefined || e.value === "" ? dash() : h("span", {}, String(e.value));
  }

  return h("div", { class: "libci-stream-detail__item" }, [
    h("span", { class: "libci-stream-detail__key" }, e.label),
    h("div", { class: "libci-stream-detail__value" }, valueNode),
  ]);
}

function renderMeta(row: ProjectActivityVO): VNode | null {
  const meta: Array<[string, string | number | null | undefined, boolean?]> = [
    [t("entity.projectActivity.props.sourceIp.label"), row.sourceIp],
    [t("entity.projectActivity.props.actorRef.label"), row.actorRef],
    [t("entity.projectActivity.props.objectId.label"), row.objectId, true],
  ];
  const items = meta.filter(([, v]) => v !== null && v !== undefined && v !== "");
  if (!items.length) {
    return null;
  }
  return h("div", { class: "libci-stream-detail__meta" }, [
    h("div", { class: "libci-activity-detail__divider" }),
    ...items.map(([label, value, mono]) =>
      h("div", { class: "libci-stream-detail__item" }, [
        h("span", { class: "libci-stream-detail__key" }, label),
        h(
          "span",
          { class: "libci-stream-detail__value" },
          mono ? h(CopyableText, { value: String(value), mono: true }) : String(value),
        ),
      ]),
    ),
  ]);
}

export function renderActor(row: ProjectActivityVO): VNode {
  return renderActorCell(row, { popover: true });
}

export function renderSummary(row: ProjectActivityVO): VNode {
  const suffix = summarySuffix(row);
  return h(
    "span",
    { class: "libci-stream-line" },
    [
      h("span", { class: "libci-activity-gutter", style: severityGutterStyle(row.severity) }),
      h("span", { class: "libci-activity-verb" }, verbOf(row)),
      suffix ? h("span", { class: "libci-activity-suffix" }, `（${suffix}）`) : null,
    ].filter(Boolean),
  );
}

export function renderExpand(row: ProjectActivityVO): VNode {
  const data = payloadOf(row);
  if (!data) {
    return h("div", { class: "libci-stream-detail" }, [
      h("h3", { class: "libci-stream-detail__title" }, t("base.props.details")),
      h("span", { class: "libci-activity-detail__empty" }, t("entity.projectActivity.props.unknown.label")),
    ]);
  }

  const entries = buildDetails(row, data);

  const reasonNode =
    "reason" in data && data.reason
      ? h("div", { class: "libci-activity-detail__reason" }, [
          h("span", { class: "libci-stream-detail__key" }, t("entity.projectActivity.props.reason.label")),
          h("span", { class: "libci-activity-detail__reason-text" }, data.reason as string),
        ])
      : null;

  return h(
    "div",
    { class: "libci-stream-detail" },
    [
      h("h3", { class: "libci-stream-detail__title" }, t("base.props.details")),
      reasonNode,
      entries.length > 0 ? h("div", { class: "libci-stream-detail__list" }, entries.map(renderEntry)) : null,
      renderMeta(row),
    ].filter(Boolean),
  );
}
