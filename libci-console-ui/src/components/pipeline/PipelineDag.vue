<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { Edge, EdgeTypesObject, Node } from "@vue-flow/core";
import { BezierEdge, useVueFlow, VueFlow } from "@vue-flow/core";
import type { JobAttemptStatus, JobRelation, JobVO, StagePlanVO } from "@/api/schema";
import { computed, markRaw, onMounted } from "vue";
import { useI18n } from "vue-i18n";
import { jobRag, manualWaitingOf, stageRag } from "@/domain/pipeline";
import { ragBorder, ragText } from "@/components/meta/pipeline";
import type { StageNodeData } from "./pipelineDagNodes";
import { CustomNode, StageNode } from "./pipelineDagNodes";

import { formatDurationRange } from "@/shared/utils/time";

const props = defineProps<{
  jobs: JobVO[];
  stages: StagePlanVO[];
  relations?: JobRelation[] | null;
}>();

const emit = defineEmits<{
  (e: "select-job", jobIid: number): void;
}>();

const EdgeTypes = { bezier: markRaw(BezierEdge) } as EdgeTypesObject;

const { t } = useI18n();

function stageLabelColor(stageJobs: JobVO[]) {
  const statuses = stageJobs
    .map(j => j.latestAttempt?.status)
    .filter((s): s is JobAttemptStatus => s != null)
    .map(status => ({ status }));
  return ragText(stageRag(statuses));
}

/** Topological order so a job's needs sit above it; independent jobs keep their original order. */
function orderStageJobs(stageJobs: JobVO[], relations: readonly JobRelation[]) {
  const byName = new Map<string, JobVO>();
  for (const j of stageJobs) {
    if (j.jobPlan?.name) {
      byName.set(j.jobPlan.name, j);
    }
  }
  const nameByIid = new Map<number, string>();
  for (const j of stageJobs) {
    if (j.iid != null && j.jobPlan?.name) {
      nameByIid.set(j.iid, j.jobPlan.name);
    }
  }
  const upstream = new Map<string, Set<string>>();
  for (const r of relations) {
    if (r.job == null || r.dependsOn == null) {
      continue;
    }
    const from = nameByIid.get(r.dependsOn);
    const to = nameByIid.get(r.job);
    if (from && to && from !== to && byName.has(from) && byName.has(to)) {
      const deps = upstream.get(to) ?? new Set<string>();
      deps.add(from);
      upstream.set(to, deps);
    }
  }
  const remaining = [...byName.keys()];
  const ordered: JobVO[] = [];
  while (remaining.length > 0) {
    const next = remaining.find(name => {
      const deps = upstream.get(name);
      return !deps || [...deps].every(dep => ordered.some(j => j.jobPlan?.name === dep));
    });
    // A cycle must not hang the layout; fall back to the original order for the rest.
    const name = next ?? remaining[0];
    if (name == null) {
      break;
    }
    const job = byName.get(name);
    if (job) {
      ordered.push(job);
    }
    remaining.splice(remaining.indexOf(name), 1);
  }
  return ordered;
}

const JOB_W = 184;
const JOB_H = 34;
const JOB_GAP = 12;
const STAGE_PAD_X = 24;
const STAGE_PAD_Y = 30;
const STAGE_GAP = 16;

const flowData = computed(() => {
  const allNodes: Node[] = [];
  const allEdges: Edge[] = [];
  const jobByName = new Map<string, JobVO>();
  for (const j of props.jobs) {
    if (j.jobPlan?.name) {
      jobByName.set(j.jobPlan.name, j);
    }
  }

  const stageGroups = new Map<number, JobVO[]>();
  const stageByJobName = new Map<string, number>();
  for (const job of props.jobs) {
    const stageIid = job.jobPlan?.stageIid ?? 0;
    const stageJobs = stageGroups.get(stageIid) ?? [];
    stageJobs.push(job);
    stageGroups.set(stageIid, stageJobs);
    if (job.jobPlan?.name) {
      stageByJobName.set(job.jobPlan.name, stageIid);
    }
  }

  if (props.relations) {
    const nameByIid = new Map<number, string>();
    for (const j of props.jobs) {
      if (j.iid != null && j.jobPlan?.name) {
        nameByIid.set(j.iid, j.jobPlan.name);
      }
    }
    for (const r of props.relations) {
      if (r.job == null || r.dependsOn == null) {
        continue;
      }
      const from = nameByIid.get(r.dependsOn) ?? String(r.dependsOn);
      const to = nameByIid.get(r.job) ?? String(r.job);
      if (from === to || !jobByName.has(from) || !jobByName.has(to)) {
        continue;
      }
      const crossStage = stageByJobName.get(from) !== stageByJobName.get(to);
      allEdges.push({
        id: `job:${from}->${to}`,
        source: from,
        target: to,
        sourceHandle: crossStage ? "out-right" : "out-bottom",
        targetHandle: crossStage ? "in-left" : "in-top",
        zIndex: 1,
        animated: true,
      });
    }
  }

  let stageLeft = 0;
  for (const s of props.stages) {
    const si = s.iid ?? 0;
    const stageJobs = stageGroups.get(si) ?? [];
    const stageId = `stage-${si}`;
    const gate = manualWaitingOf(stageJobs);
    const stageData = {
      label: s.name,
      labelColor: stageLabelColor(stageJobs),
      padX: STAGE_PAD_X,
      manualWaitingCount: gate.count,
      manualWaitingLabel: gate.count ? t("entity.pipeline.props.manualWaiting.desc", { n: gate.count }) : undefined,
      manualJobIid: gate.firstIid,
    };

    if (stageJobs.length === 0) {
      allNodes.push({
        id: stageId,
        type: "stage",
        position: { x: stageLeft, y: 0 },
        data: stageData,
        zIndex: 0,
        style: {
          width: "180px",
          height: "64px",
          backgroundColor: "color-mix(in srgb, var(--libci-color-bg-elevated) 60%, transparent)",
          border: "1px solid color-mix(in srgb, var(--libci-color-border) 70%, transparent)",
          borderRadius: "10px",
        },
        draggable: false,
      });
      stageLeft += 180 + STAGE_GAP;
      continue;
    }

    const orderedJobs = orderStageJobs(stageJobs, props.relations ?? []);
    const stageW = JOB_W + STAGE_PAD_X * 2;
    const stageH = STAGE_PAD_Y + orderedJobs.length * JOB_H + (orderedJobs.length - 1) * JOB_GAP + 8;

    allNodes.push({
      id: stageId,
      type: "stage",
      position: { x: stageLeft, y: 0 },
      data: stageData,
      zIndex: 0,
      style: {
        width: `${stageW}px`,
        height: `${stageH}px`,
        backgroundColor: "color-mix(in srgb, var(--libci-color-bg-elevated) 60%, transparent)",
        border: "1px solid color-mix(in srgb, var(--libci-color-border) 70%, transparent)",
        borderRadius: "10px",
      },
      draggable: false,
    });

    orderedJobs.forEach((j, index) => {
      const name = j.jobPlan?.name;
      if (!name) {
        return;
      }
      const a = j.latestAttempt;
      const status = a?.status ?? "created";
      allNodes.push({
        id: name,
        type: "custom",
        parentNode: stageId,
        position: { x: STAGE_PAD_X, y: STAGE_PAD_Y + index * (JOB_H + JOB_GAP) },
        zIndex: 2,
        data: {
          label: name,
          status,
          duration:
            a?.startedAt && !a?.completedAt
              ? t("cmp.state.inProgress")
              : formatDurationRange(a?.startedAt, a?.completedAt),
          rag: jobRag(status),
          ragColor: ragBorder(jobRag(status)),
        },
        draggable: false,
        extent: "parent",
      });
    });

    stageLeft += stageW + STAGE_GAP;
  }

  return {
    nodes: allNodes,
    edges: allEdges,
  };
});

const flowNodes = computed(() => flowData.value.nodes);
const flowEdges = computed(() => flowData.value.edges);

const { fitView, onNodeClick } = useVueFlow();

// fitView must be delayed until layout settles and cancelled on unmount, or it acts on a destroyed instance.
let fitTimer: ReturnType<typeof setTimeout> | undefined;
onMounted(() => {
  fitTimer = setTimeout(fitView, 250, { padding: 0.2 });
});
onBeforeUnmount(() => window.clearTimeout(fitTimer));

onNodeClick(({ node }) => {
  if (node.type === "group") {
    return;
  }
  if (node.type === "stage") {
    const manualJobIid = (node.data as StageNodeData | undefined)?.manualJobIid;
    if (manualJobIid != null) {
      emit("select-job", manualJobIid);
    }
    return;
  }
  const job = props.jobs.find(j => j.jobPlan?.name === node.id);
  if (job?.iid != null) {
    emit("select-job", job.iid);
  }
});
</script>

<template>
  <div class="libci-pipeline-dag">
    <VueFlow
      :default-edge-options="{
        type: 'bezier',
        style: { stroke: 'var(--libci-color-text-tertiary)', strokeWidth: '1' },
      }"
      :default-node-type="() => 'custom'"
      :edge-types="EdgeTypes"
      :edges="flowEdges"
      :fit-view-on-init="true"
      :max-zoom="2"
      :min-zoom="0.3"
      :node-types="{ custom: CustomNode, stage: StageNode }"
      :nodes="flowNodes"
      class="libci-pipeline-dag__canvas"
    />
  </div>
</template>

<style>
@import url("@vue-flow/core/dist/style.css");
@import url("@vue-flow/core/dist/theme-default.css");

.libci-pipeline-dag-stage {
  --libci-stage-label: var(--libci-color-text-tertiary);
  --libci-stage-pad-x: 24px;
  --libci-stage-manual: var(--libci-color-manual);

  position: relative;
  width: 100%;
  height: 100%;
}

.libci-pipeline-dag-stage__label {
  position: absolute;
  top: 6px;
  left: var(--libci-stage-pad-x);
  right: var(--libci-stage-pad-x);
  font-size: var(--text-xs);
  font-weight: 600;
  line-height: 18px;
  color: var(--libci-stage-label);
}

.libci-pipeline-dag-stage__label--gated {
  right: 72px;
}

.libci-pipeline-dag-stage__manual {
  position: absolute;
  top: 6px;
  right: 10px;
  z-index: 1;
  display: inline-flex;
  align-items: center;
  gap: 3px;
  height: 18px;
  padding: 0 6px;
  border-radius: 999px;
  font-size: var(--text-10);
  font-weight: 600;
  font-variant-numeric: tabular-nums;
  color: var(--libci-stage-manual);
  background: color-mix(in srgb, var(--libci-stage-manual) 14%, transparent);
  transition: background var(--transition-fast);
}

.libci-pipeline-dag-stage--gated {
  cursor: pointer;
}

.libci-pipeline-dag-stage--gated:hover .libci-pipeline-dag-stage__manual {
  background: color-mix(in srgb, var(--libci-stage-manual) 26%, transparent);
}

.libci-pipeline-dag-node {
  --libci-node-rag: var(--libci-color-neutral);

  position: relative;
  display: flex;
  align-items: center;
  width: 184px;
  height: 34px;
  padding-inline: var(--space-md);
  background: var(--libci-color-bg-elevated);
  border: 1.5px solid var(--libci-node-rag);
  border-radius: 999px;
  overflow: hidden;
  cursor: pointer;
  user-select: none;
  transition: background var(--transition-fast);
}

.libci-pipeline-dag-node:hover {
  background: var(--libci-color-bg-hover);
}

/* A single arc travels the state frame; the frame itself stays still so the RAG colour reads without flicker. */
.libci-pipeline-dag-node--running::after {
  content: "";
  position: absolute;
  inset: 0;
  padding: 1.5px;
  border-radius: inherit;
  background: conic-gradient(
    from var(--libci-rag-angle),
    transparent 0deg,
    var(--libci-node-rag) 40deg,
    transparent 80deg
  );
  mask:
    linear-gradient(#000 0 0) content-box,
    linear-gradient(#000 0 0);
  mask-composite: exclude;
  animation: libci-rag-spin 1.6s linear infinite;
  pointer-events: none;
}

/* Anchors stay functional for edges but invisible so the pill keeps its clean silhouette. */
.libci-pipeline-dag-node .vue-flow__handle {
  width: 1px;
  height: 1px;
  min-width: 1px;
  min-height: 1px;
  border: 0;
  background: transparent;
  opacity: 0;
}

.libci-pipeline-dag-node__body {
  flex: 1 1 0%;
  min-width: 0;
}

.libci-pipeline-dag-node__name {
  font-weight: 600;
  font-size: var(--text-sm);
  color: var(--libci-color-text-primary);
}

.libci-pipeline-dag-node__time {
  flex-shrink: 0;
  padding-left: var(--space-sm);
  font-variant-numeric: tabular-nums;
}

.libci-pipeline-dag-node__duration {
  font-size: var(--text-xs);
  color: var(--libci-color-text-tertiary);
}

.libci-pipeline-dag-node--grey .libci-pipeline-dag-node__name,
.libci-pipeline-dag-node--grey .libci-pipeline-dag-node__duration {
  color: var(--libci-color-text-tertiary);
}
</style>

<style scoped>
.libci-pipeline-dag {
  width: 100%;
  height: 100%;
}

.libci-pipeline-dag__canvas {
  width: 100%;
  height: 100%;
  background-color: var(--libci-color-bg-subtle);
  background-image: radial-gradient(
    circle,
    color-mix(in srgb, var(--libci-color-border) 85%, transparent) 1.4px,
    transparent 1.4px
  );
  background-size: 20px 20px;
}
</style>
