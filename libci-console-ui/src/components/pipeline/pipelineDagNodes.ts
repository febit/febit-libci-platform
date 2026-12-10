/*
 * Copyright 2026-present febit.org (support@febit.org)
 *
 * SPDX-License-Identifier: Apache-2.0
 */
import type { RagLevel } from "@/domain/pipeline";
import { Handle, Position } from "@vue-flow/core";
import { ENUMS, PIPELINE_STATUS_ICON } from "@/components/meta/enums";
import { h, markRaw } from "vue";

export interface JobNodeData {
  label: string;
  status: string;
  duration: string;
  rag: RagLevel;
  ragColor: string;
}

export interface StageNodeData {
  label?: string;
  labelColor?: string;
  padX?: number;
  manualWaitingCount?: number;
  manualWaitingLabel?: string;
  /** First gate in the stage; clicking the stage opens it instead of doing nothing. */
  manualJobIid?: number;
}

/** Same icon the job chip uses for `manual`, so the stage badge and its jobs read as one signal. */
const MANUAL_GATE_ICON = PIPELINE_STATUS_ICON.manual;

// Read `data` inside the render closure: VueFlow replaces the node's `data` object on update, so a `const node =
// nodeProps.data` captured at setup would stay stale and the node would never reflect realtime status changes.
export const CustomNode = markRaw({
  props: { data: Object },
  emits: ["click"],
  setup(nodeProps: { data: JobNodeData }, { emit: emitFn }: { emit: (e: "click") => void }) {
    return () => {
      const node = nodeProps.data;
      const isRunning = node?.status === "running";

      const classes = [
        "libci-pipeline-dag-node",
        isRunning && "libci-pipeline-dag-node--running",
        node?.rag === "grey" && "libci-pipeline-dag-node--grey",
      ]
        .filter(Boolean)
        .join(" ");

      return h(
        "div",
        { class: classes, style: { "--libci-node-rag": node?.ragColor }, onClick: () => emitFn("click") },
        [
          h(Handle, { type: "target", position: Position.Left, id: "in-left" }),
          h(Handle, { type: "target", position: Position.Top, id: "in-top" }),
          h("div", { class: "libci-pipeline-dag-node__body" }, [
            h("span", { class: "libci-pipeline-dag-node__name libci-truncate" }, node?.label),
          ]),
          h("div", { class: "libci-pipeline-dag-node__time" }, [
            h("span", { class: "libci-pipeline-dag-node__duration" }, node?.duration),
          ]),
          h(Handle, { type: "source", position: Position.Right, id: "out-right" }),
          h(Handle, { type: "source", position: Position.Bottom, id: "out-bottom" }),
        ],
      );
    };
  },
});

export const StageNode = markRaw({
  props: { data: Object },
  setup(nodeProps: { data: StageNodeData }) {
    return () => {
      const stage = nodeProps.data;
      return h(
        "div",
        {
          // A gated stage is clickable anywhere, so the whole surface must say so, not just the badge.
          class: ["libci-pipeline-dag-stage", stage?.manualJobIid != null && "libci-pipeline-dag-stage--gated"],
          style: {
            "--libci-stage-label": stage?.labelColor ?? "var(--libci-color-text-tertiary)",
            "--libci-stage-pad-x": `${stage?.padX ?? 24}px`,
            "--libci-stage-manual": ENUMS.jobAttemptStatus.manual.color,
          },
        },
        [
          h(
            "span",
            {
              class: [
                "libci-pipeline-dag-stage__label",
                "libci-truncate",
                stage?.manualWaitingCount && "libci-pipeline-dag-stage__label--gated",
              ],
              title: stage?.label,
            },
            stage?.label ?? "",
          ),
          stage?.manualWaitingCount
            ? h("span", { class: "libci-pipeline-dag-stage__manual", title: stage.manualWaitingLabel }, [
                MANUAL_GATE_ICON ? h(MANUAL_GATE_ICON, { size: 11 }) : null,
                String(stage.manualWaitingCount),
              ])
            : null,
        ],
      );
    };
  },
});
