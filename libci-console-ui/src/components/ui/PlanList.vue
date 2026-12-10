<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { PlanGroup, PlanItem, PlanState } from "./plan-list";
import { NButton } from "naive-ui";
import { ref } from "vue";
import IconLucideChevronDown from "~icons/lucide/chevron-down";
import IconLucideCircleCheck from "~icons/lucide/circle-check";
import IconLucideCircleDot from "~icons/lucide/circle-dot";
import IconLucideCircleX from "~icons/lucide/circle-x";
import IconLucideClock from "~icons/lucide/clock";
import LoadingDotsFade from "@/shared/components/ui/LoadingDotsFade.vue";
import WidgetState from "@/components/ui/WidgetState.vue";

defineOptions({ name: "PlanList" });

withDefaults(
  defineProps<{
    title: string;
    progressText: string;
    introText: string;
    doneCount: number;
    totalCount: number;
    groups: PlanGroup[];
    tasks?: PlanItem[];
    finalTask?: PlanItem;
    finished?: boolean;
    readyText?: string;
    successText?: string;
  }>(),
  {
    tasks: () => [],
    finalTask: undefined,
    finished: false,
    readyText: undefined,
    successText: undefined,
  },
);

const expanded = ref<Record<string, boolean>>({});

function isExpanded(key: string): boolean {
  return expanded.value[key] !== false;
}

function toggleGroup(key: string): void {
  expanded.value[key] = !isExpanded(key);
}

function groupDoneCount(group: PlanGroup): number {
  return group.items.filter(item => item.state === "done").length;
}

function stateIcon(state: PlanState) {
  if (state === "done") {
    return IconLucideCircleCheck;
  }
  if (state === "running") {
    return LoadingDotsFade;
  }
  if (state === "failed") {
    return IconLucideCircleX;
  }
  return state === "partial" ? IconLucideCircleDot : IconLucideClock;
}
</script>

<template>
  <div :class="{ 'libci-plan--finished': finished }" class="libci-plan">
    <div class="libci-plan__head">
      <h3 class="libci-plan__title">{{ title }}</h3>
      <span class="libci-plan__progress-text" role="status">{{ progressText }}</span>
    </div>
    <div
      :aria-label="progressText"
      :aria-valuemax="totalCount"
      :aria-valuenow="doneCount"
      aria-valuemin="0"
      class="libci-plan__progress"
      role="progressbar"
    >
      <span
        :style="{ width: `${totalCount === 0 ? 0 : Math.round((doneCount / totalCount) * 100)}%` }"
        class="libci-plan__progress-fill"
      />
    </div>
    <p class="libci-plan__intro">{{ introText }}</p>

    <ul class="libci-plan__tasks">
      <li v-for="task in tasks" :key="task.id" :class="`libci-plan__task--${task.state}`" class="libci-plan__task">
        <span aria-hidden="true" class="libci-plan__icon">
          <component :is="stateIcon(task.state)" :size="18" />
        </span>
        <span class="libci-plan__label">{{ task.label }}</span>
        <span :class="`libci-plan__state--${task.state}`" class="libci-plan__state">{{ task.stateLabel }}</span>
      </li>

      <li v-for="group in groups" :key="group.key" class="libci-plan__group">
        <div :class="`libci-plan__task--${group.state}`" class="libci-plan__task libci-plan__task--group">
          <span aria-hidden="true" class="libci-plan__icon">
            <component :is="stateIcon(group.state)" :size="18" />
          </span>
          <h4 class="libci-plan__label libci-plan__label--group">{{ group.title }}</h4>
          <span class="libci-plan__group-action">{{ group.action }}</span>
          <span class="libci-plan__group-count">{{ groupDoneCount(group) }}/{{ group.items.length }}</span>
          <NButton
            :aria-expanded="isExpanded(group.key)"
            :aria-label="group.title"
            quaternary
            size="tiny"
            @click="toggleGroup(group.key)"
          >
            <IconLucideChevronDown
              :class="{ 'libci-plan__chevron--collapsed': !isExpanded(group.key) }"
              :size="16"
              class="libci-plan__chevron"
            />
          </NButton>
        </div>
        <div v-show="isExpanded(group.key)" class="libci-plan__group-body">
          <WidgetState v-if="group.loading" kind="loading" />
          <WidgetState v-else-if="group.error" :error="group.error" :retry="group.retry" kind="error" />
          <WidgetState v-else-if="group.items.length === 0" :message="group.emptyText" kind="empty" />
          <ul v-else class="libci-plan__group-items">
            <li
              v-for="item in group.items"
              :key="item.id"
              :class="`libci-plan__task--${item.state}`"
              class="libci-plan__task libci-plan__task--child"
            >
              <span aria-hidden="true" class="libci-plan__icon">
                <component :is="stateIcon(item.state)" :size="18" />
              </span>
              <span class="libci-plan__label libci-truncate">{{ item.label }}</span>
              <slot :group="group" :item="item" name="item-extra" />
              <span :class="`libci-plan__state--${item.state}`" class="libci-plan__state">{{ item.stateLabel }}</span>
            </li>
          </ul>
        </div>
      </li>

      <li
        v-if="finalTask"
        :class="`libci-plan__task--${finalTask.state}`"
        class="libci-plan__task libci-plan__task--final"
      >
        <span aria-hidden="true" class="libci-plan__icon">
          <component :is="stateIcon(finalTask.state)" :size="18" />
        </span>
        <span class="libci-plan__label">{{ finalTask.label }}</span>
        <span :class="`libci-plan__state--${finalTask.state}`" class="libci-plan__state">
          {{ finalTask.stateLabel }}
        </span>
      </li>
    </ul>

    <p v-if="readyText && !finished" class="libci-plan__notice" role="status">
      <IconLucideCircleCheck :size="16" aria-hidden="true" />
      <span>{{ readyText }}</span>
    </p>
    <p v-if="successText && finished" class="libci-plan__notice" role="status">
      <IconLucideCircleCheck :size="16" aria-hidden="true" />
      <span>{{ successText }}</span>
    </p>
  </div>
</template>

<style scoped>
.libci-plan {
  display: flex;
  flex-direction: column;
  gap: var(--space-sm);
}

.libci-plan__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-sm);
}

.libci-plan__title {
  margin: 0;
  font-size: var(--text-base);
  font-weight: 600;
  color: var(--libci-color-text-primary);
}

.libci-plan__progress-text {
  flex: 0 0 auto;
  font-size: var(--text-xs);
  font-variant-numeric: tabular-nums;
  color: var(--libci-color-text-tertiary);
}

.libci-plan__progress {
  height: 4px;
  overflow: hidden;
  border-radius: var(--radius-pill);
  background: var(--libci-color-bg-hover);
}

.libci-plan__progress-fill {
  display: block;
  height: 100%;
  border-radius: inherit;
  background: var(--libci-color-primary);
  transition:
    width var(--transition-base) var(--ease-standard),
    background-color var(--transition-base) var(--ease-standard);
}

.libci-plan--finished .libci-plan__progress-fill {
  background: var(--libci-color-success);
}

.libci-plan__intro {
  margin: 0;
  font-size: var(--text-xs);
  color: var(--libci-color-text-tertiary);
}

.libci-plan__tasks,
.libci-plan__group-items {
  display: flex;
  flex-direction: column;
  gap: var(--space-6);
  margin: 0;
  padding: 0;
  list-style: none;
}

.libci-plan__group {
  display: flex;
  flex-direction: column;
  gap: var(--space-6);
}

.libci-plan__group-body {
  display: flex;
  flex-direction: column;
  gap: var(--space-6);
  margin-left: 17px;
  padding-left: var(--space-md);
  border-left: 1px solid var(--libci-color-border);
}

.libci-plan__chevron {
  transition: transform var(--transition-fast) var(--ease-standard);
}

.libci-plan__chevron--collapsed {
  transform: rotate(-90deg);
}

.libci-plan__group-action,
.libci-plan__group-count {
  flex: 0 0 auto;
  font-size: var(--text-xs);
  color: var(--libci-color-text-tertiary);
}

.libci-plan__group-count {
  padding: 1px var(--space-xs);
  border-radius: var(--radius-pill);
  background: var(--libci-color-bg-hover);
  font-variant-numeric: tabular-nums;
}

.libci-plan__task {
  display: flex;
  align-items: center;
  gap: var(--space-sm);
  min-height: 36px;
  padding: var(--space-xs) var(--space-sm);
  border: 1px solid var(--libci-color-border-soft);
  border-radius: var(--radius-md);
  background: var(--libci-color-surface-bg);
  transition:
    border-color var(--transition-fast) var(--ease-standard),
    background-color var(--transition-fast) var(--ease-standard);
}

.libci-plan__task--group {
  border-color: var(--libci-color-border);
  background: var(--libci-color-bg-muted);
}

.libci-plan__task--child {
  min-height: 30px;
  padding: 2px var(--space-xs);
  border-color: transparent;
  background: transparent;
}

.libci-plan__task--child.libci-plan__task--running {
  border-color: transparent;
}

.libci-plan__task--child.libci-plan__task--done,
.libci-plan__task--child.libci-plan__task--failed {
  background: transparent;
  border-color: transparent;
}

.libci-plan__label--group {
  font-weight: 600;
}

.libci-plan__task--final {
  margin-top: var(--space-6);
  border-color: var(--libci-color-border);
  border-top-style: dashed;
  background: var(--libci-color-bg-subtle);
}

.libci-plan__task--running,
.libci-plan__task--partial {
  border-color: var(--libci-color-primary);
  background: var(--libci-color-primary-soft);
}

.libci-plan__task--partial .libci-plan__icon {
  color: var(--libci-color-primary);
}

.libci-plan__task--done {
  background: var(--libci-color-bg-muted);
}

.libci-plan__task--failed {
  border-color: var(--libci-color-danger);
  background: var(--libci-color-danger-bg);
}

.libci-plan__icon {
  display: inline-flex;
  flex: 0 0 18px;
  align-items: center;
  justify-content: center;
  color: var(--libci-color-text-tertiary);
}

.libci-plan__label {
  flex: 1 1 auto;
  min-width: 0;
  font-size: var(--text-base);
  font-weight: 500;
  color: var(--libci-color-text-primary);
}

.libci-plan__state {
  flex: 0 0 auto;
  padding: 1px var(--space-xs);
  border-radius: var(--radius-pill);
  background: var(--libci-color-bg-hover);
  font-size: var(--text-xs);
  color: var(--libci-color-text-secondary);
}

.libci-plan__state--pending {
  background: var(--libci-color-bg-muted);
  color: var(--libci-color-text-tertiary);
}

.libci-plan__state--running {
  background: var(--libci-color-primary-soft);
  color: var(--libci-color-primary);
}

.libci-plan__state--done {
  background: var(--libci-color-success-bg);
  color: var(--libci-color-success);
}

.libci-plan__state--failed {
  background: var(--libci-color-danger-bg);
  color: var(--libci-color-danger);
}

.libci-plan__task--done .libci-plan__icon {
  color: var(--libci-color-success);
}

.libci-plan__task--done .libci-plan__label {
  color: var(--libci-color-text-secondary);
}

.libci-plan__task--running .libci-plan__icon {
  color: var(--libci-color-primary);
}

.libci-plan__task--failed .libci-plan__icon {
  color: var(--libci-color-danger);
}

.libci-plan__notice {
  display: flex;
  align-items: center;
  gap: var(--space-xs);
  margin: 0;
  padding: var(--space-sm);
  border: 1px solid var(--libci-color-border-soft);
  border-left: 3px solid var(--libci-color-success);
  border-radius: var(--radius-md);
  background: var(--libci-color-success-bg);
  font-size: var(--text-base);
  color: var(--libci-color-text-primary);
}

.libci-plan__notice svg {
  flex: 0 0 auto;
  color: var(--libci-color-success);
}
</style>
