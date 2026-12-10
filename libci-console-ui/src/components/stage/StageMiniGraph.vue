<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { StageStatus } from "@/api/schema";
import IconLucideCheck from "~icons/lucide/check";
import IconLucideCircleSlash from "~icons/lucide/circle-slash";
import IconLucideLoader from "~icons/lucide/loader";
import IconLucideX from "~icons/lucide/x";
import { ENUMS } from "@/components/meta/enums";

export interface StageGraphStage {
  name: string;
  slug?: string;
  iid?: number;
  status?: StageStatus | string | null;
}

withDefaults(
  defineProps<{
    stages: StageGraphStage[];
    clickable?: boolean;
  }>(),
  { clickable: false },
);

const emit = defineEmits<{ (e: "select", iid: number): void }>();

const NEUTRAL = "var(--libci-color-border-hover)";

function resolveColor(status?: StageStatus | string | null): string {
  if (!status) {
    return NEUTRAL;
  }
  return ENUMS.stageStatus[status as StageStatus]?.color ?? NEUTRAL;
}

function isActive(status?: StageStatus | string | null): boolean {
  return status === "running" || status === "canceling";
}

function gapColor(prevStage?: StageGraphStage): string {
  if (!prevStage?.status) {
    return NEUTRAL;
  }
  const c = resolveColor(prevStage.status);
  return c === resolveColor("success") ? resolveColor("success") : NEUTRAL;
}
</script>

<template>
  <div :class="{ 'is-clickable': clickable }" class="libci-stage-graph">
    <template v-for="(stage, i) in stages" :key="stage.iid ?? i">
      <NButton
        v-if="clickable"
        class="libci-stage-graph__node"
        quaternary
        @click="stage.iid != null && emit('select', stage.iid)"
      >
        <span
          :class="{ 'is-active': isActive(stage.status) }"
          :style="{ '--dot-color': resolveColor(stage.status) }"
          class="libci-stage-graph__dot"
        >
          <IconLucideLoader
            v-if="isActive(stage.status)"
            :size="11"
            class="libci-stage-graph__dot-icon libci-status-spin"
          />
          <IconLucideCheck v-else-if="stage.status === 'success'" :size="11" class="libci-stage-graph__dot-icon" />
          <IconLucideX v-else-if="stage.status === 'failed'" :size="11" class="libci-stage-graph__dot-icon" />
          <IconLucideCircleSlash
            v-else-if="stage.status === 'canceled'"
            :size="11"
            class="libci-stage-graph__dot-icon"
          />
        </span>
        <span :title="stage.name" class="libci-stage-graph__name libci-truncate">{{ stage.name }}</span>
      </NButton>

      <span v-else class="libci-stage-graph__node">
        <span
          :class="{ 'is-active': isActive(stage.status) }"
          :style="{ '--dot-color': resolveColor(stage.status) }"
          class="libci-stage-graph__dot"
        >
          <IconLucideLoader
            v-if="isActive(stage.status)"
            :size="11"
            class="libci-stage-graph__dot-icon libci-status-spin"
          />
          <IconLucideCheck v-else-if="stage.status === 'success'" :size="11" class="libci-stage-graph__dot-icon" />
          <IconLucideX v-else-if="stage.status === 'failed'" :size="11" class="libci-stage-graph__dot-icon" />
          <IconLucideCircleSlash
            v-else-if="stage.status === 'canceled'"
            :size="11"
            class="libci-stage-graph__dot-icon"
          />
        </span>
        <span :title="stage.name" class="libci-stage-graph__name libci-truncate">{{ stage.name }}</span>
      </span>

      <span v-if="i < stages.length - 1" :style="{ background: gapColor(stages[i]) }" class="libci-stage-graph__line" />
    </template>
  </div>
</template>

<style scoped>
.libci-stage-graph {
  display: flex;
  align-items: center;
  flex-wrap: nowrap;
  gap: 0;
}

.libci-stage-graph__node {
  display: inline-flex;
  flex-direction: column;
  align-items: center;
  gap: 3px;
  height: auto;
  padding: var(--space-2) 1px;
  border: none;
  background: none;
  font: inherit;
  color: inherit;
}

/* The class serves both span and NButton, so the NButton content wrapper must carry the vertical flex layout. */
.libci-stage-graph__node :deep(.n-button__content) {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 3px;
}

.libci-stage-graph.is-clickable .libci-stage-graph__node {
  border-radius: var(--radius-md);
  cursor: pointer;
  transition:
    background-color var(--transition-fast) var(--ease-standard),
    box-shadow var(--transition-fast) var(--ease-standard);
}

.libci-stage-graph.is-clickable .libci-stage-graph__node:hover {
  background: var(--libci-color-bg-hover);
  box-shadow: inset 0 0 0 1px var(--libci-color-primary-alpha-border);
}

.libci-stage-graph.is-clickable .libci-stage-graph__node:active {
  background: var(--libci-color-primary-alpha);
}

.libci-stage-graph__dot {
  width: 18px;
  height: 18px;
  border-radius: 50%;
  background: var(--dot-color, var(--libci-color-border-hover));
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
  transition:
    background var(--transition-base),
    transform var(--transition-base),
    box-shadow var(--transition-base);
}

.libci-stage-graph__dot.is-active {
  animation: libci-sg-pulse 1.2s ease-in-out infinite;
  box-shadow: 0 0 0 0 color-mix(in srgb, var(--dot-color, var(--libci-color-border-hover)) 40%, transparent);
}

@keyframes libci-sg-pulse {
  0% {
    box-shadow: 0 0 0 0 color-mix(in srgb, var(--dot-color, var(--libci-color-border-hover)) 40%, transparent);
  }

  50% {
    box-shadow: 0 0 0 5px color-mix(in srgb, var(--dot-color, var(--libci-color-border-hover)) 0%, transparent);
  }

  100% {
    box-shadow: 0 0 0 0 color-mix(in srgb, var(--dot-color, var(--libci-color-border-hover)) 0%, transparent);
  }
}

.libci-stage-graph__dot-icon {
  color: var(--libci-color-on-fill);
}

.libci-stage-graph__name {
  font-size: var(--text-10);
  color: var(--libci-color-text-tertiary);
  max-width: 72px;
  text-align: center;
}

.libci-stage-graph__line {
  width: 18px;
  height: 2px;
  flex-shrink: 0;
  margin-bottom: var(--space-md);
}
</style>
