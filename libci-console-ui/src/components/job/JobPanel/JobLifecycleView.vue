<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { Component } from "vue";
import { computed } from "vue";
import type { JobPlanVO, JobRelation, JobVO } from "@/api/schema";
import { useI18n } from "vue-i18n";
import IconLucideArrowDown from "~icons/lucide/arrow-down";
import IconLucideArrowUp from "~icons/lucide/arrow-up";
import IconLucideCalendarClock from "~icons/lucide/calendar-clock";
import IconLucideClock from "~icons/lucide/clock";
import IconLucideFileText from "~icons/lucide/file-text";
import IconLucideFlag from "~icons/lucide/flag";
import IconLucideFolderGit2 from "~icons/lucide/folder-git-2";
import IconLucideHourglass from "~icons/lucide/hourglass";
import IconLucideMilestone from "~icons/lucide/milestone";
import IconLucidePlay from "~icons/lucide/play";
import IconLucidePlus from "~icons/lucide/plus";
import IconLucideWaypoints from "~icons/lucide/waypoints";
import { jobAttemptDurationText } from "@/domain/pipeline";
import { autoTagBaseColor } from "@/shared/utils/tagColors";
import { formatDurationRange, formatExactTime } from "@/shared/utils/time";

const props = defineProps<{
  job: JobVO | null;
  plan: JobPlanVO | null;
  planLoading: boolean;
}>();

const emit = defineEmits<{
  (e: "view-log", attempt: number): void;
}>();

const { t } = useI18n();

const attempt = computed(() => props.job?.latestAttempt ?? null);

function viewLog(): void {
  const value = attempt.value?.attempt;
  if (value != null) {
    emit("view-log", value);
  }
}

const isFailedStatus = computed(() => {
  const s = attempt.value?.status;
  return s === "failed" || s === "canceled";
});
const isManual = computed(() => attempt.value?.status === "manual");

const lifecycleCurrent = computed(() => {
  if (!attempt.value) {
    return 0;
  }
  if (attempt.value.completedAt) {
    return 3;
  }
  if (attempt.value.startedAt) {
    return 2;
  }
  if (attempt.value.scheduledAt) {
    return 1;
  }
  return 0;
});

const lifecycleStatus = computed<"wait" | "process" | "finish" | "error">(() => {
  if (!attempt.value) {
    return "wait";
  }
  if (isFailedStatus.value) {
    return "error";
  }
  if (attempt.value.completedAt) {
    return "finish";
  }
  return "process";
});

const queueDuration = computed(() => {
  if (!attempt.value?.scheduledAt || !attempt.value?.startedAt) {
    return "";
  }
  return formatDurationRange(attempt.value.scheduledAt, attempt.value.startedAt);
});

const now = useNow({ scheduler: cb => useIntervalFn(cb, 1000) });
const runDurationText = computed(() => jobAttemptDurationText(attempt.value, now.value.getTime()));

const depList = computed<JobRelation[]>(() => {
  const iid = props.job?.jobPlan?.iid;
  return props.plan?.relations?.filter(r => r.job === iid) ?? [];
});
const reversedDepList = computed<JobRelation[]>(() => {
  const iid = props.job?.jobPlan?.iid;
  return props.plan?.relations?.filter(r => r.dependsOn === iid) ?? [];
});

const jobTags = computed<string[]>(() => {
  const tags = props.plan?.spec?.tags;
  return Array.isArray(tags) ? (tags as unknown[]).map(String) : [];
});

type LifecycleState = "done" | "active" | "error" | "wait";

interface LifecycleItem {
  key: number;
  name: string;
  icon: Component;
  state: LifecycleState;
  time?: string;
}

const lifecycleItems = computed<LifecycleItem[]>(() => {
  const cur = lifecycleCurrent.value;
  const status = lifecycleStatus.value;
  const stateOf = (idx: number): LifecycleState => {
    if (status === "error" && idx === cur) {
      return "error";
    }
    if (idx < cur || status === "finish") {
      return "done";
    }
    if (idx === cur && status === "process") {
      return "active";
    }
    return "wait";
  };

  const a = attempt.value;
  const job = props.job;
  return [
    {
      key: 0,
      name: t("entity.job.lifecycle.create.label"),
      icon: IconLucidePlus,
      state: stateOf(0),
      time: job?.createdAt ? formatExactTime(job.createdAt) : undefined,
    },
    {
      key: 1,
      name: t("entity.job.lifecycle.scheduled.label"),
      icon: IconLucideCalendarClock,
      state: stateOf(1),
      time: a?.scheduledAt ? formatExactTime(a.scheduledAt) : undefined,
    },
    {
      key: 2,
      name: t("entity.job.lifecycle.running.label"),
      icon: IconLucidePlay,
      state: stateOf(2),
      time: a?.startedAt ? formatExactTime(a.startedAt) : undefined,
    },
    {
      key: 3,
      name: t("entity.job.lifecycle.result.label"),
      icon: IconLucideFlag,
      state: stateOf(3),
      time: a?.completedAt ? formatExactTime(a.completedAt) : undefined,
    },
  ];
});

interface DepChip {
  label: string;
  relation?: JobRelation;
  /** down = this job depends on it; up = it depends on this job. */
  direction: "down" | "up";
}

const depChips = computed<DepChip[]>(() => {
  const chips: DepChip[] = [];
  const seen = new Set<string>();
  const push = (label: string, relation: JobRelation | undefined, direction: DepChip["direction"]) => {
    if (seen.has(label)) {
      return;
    }
    seen.add(label);
    chips.push({ label, relation, direction });
  };
  for (const d of props.plan?.dependencies ?? []) {
    push(d.job ?? t("base.props.job"), { optional: d.optional, artifacts: d.artifacts }, "down");
  }
  for (const r of depList.value) {
    push(`#${r.dependsOn}`, r, "down");
  }
  for (const r of reversedDepList.value) {
    push(`#${r.job}`, r, "up");
  }
  return chips;
});

const commitLines = computed(() => {
  const p = props.job?.pipeline;
  const lines: { sha?: string; text?: string }[] = [];
  if (p?.plan?.commitSha) {
    lines.push({ sha: p.plan.commitSha, text: p.plan.commitTitle ?? undefined });
  }
  return lines;
});
</script>

<template>
  <div v-if="job" class="libci-job-lifecycle">
    <div class="libci-job-lifecycle__caption">
      {{ t("feat.projectJobs.section.thisExecution.label") }}
    </div>
    <div class="libci-lifecycle">
      <div v-for="item in lifecycleItems" :key="item.key" class="libci-lifecycle__item">
        <span :class="`is-${item.state}`" class="libci-lifecycle__icon">
          <component :is="item.icon" :size="14" />
        </span>

        <div class="libci-lifecycle__body">
          <div class="libci-lifecycle__head">
            <span class="libci-lifecycle__name">{{ item.name }}</span>
            <span :class="{ 'is-empty': !item.time }" class="libci-lifecycle__time">{{ item.time ?? "—" }}</span>
          </div>

          <div v-if="item.key === 0" class="libci-lifecycle__lines">
            <div v-if="job.pipeline?.iid || job.gitRepo || job.jobPlan?.stage" key="meta" class="libci-lifecycle__line">
              <PipelineDisplay
                v-if="job.pipeline?.iid"
                :pipeline="job.pipeline"
                :show-status-dot="false"
                class="libci-lifecycle__object"
              >
                <template #trigger>
                  <Chip bordered>
                    <template #prefix>
                      <IconLucideWaypoints :size="12" />
                    </template>
                    #{{ job.pipeline.iid }}
                  </Chip>
                </template>
              </PipelineDisplay>
              <GitRepoDisplay v-if="job.gitRepo" :repo="job.gitRepo" :show-path="false" class="libci-lifecycle__object">
                <template #trigger>
                  <Chip bordered>
                    <template #prefix>
                      <IconLucideFolderGit2 :size="12" />
                    </template>
                    {{ job.gitRepo.name ?? job.gitRepoId }}
                  </Chip>
                </template>
              </GitRepoDisplay>
              <StageDisplay
                v-if="job.jobPlan?.stage"
                :stage="job.jobPlan.stage"
                :stage-iid="job.jobPlan.stageIid"
                class="libci-lifecycle__object"
              >
                <template #trigger>
                  <Chip bordered>
                    <template #prefix>
                      <IconLucideMilestone :size="12" />
                    </template>
                    {{ job.jobPlan.stage }}
                  </Chip>
                </template>
              </StageDisplay>
            </div>
            <div v-for="(c, i) in commitLines" :key="`commit-${i}`" class="libci-lifecycle__line">
              <CommitShaDisplay :sha="c.sha" />
              <span v-if="c.text" class="libci-lifecycle__text libci-truncate">{{ c.text }}</span>
            </div>
          </div>

          <div v-else-if="item.key === 1" class="libci-lifecycle__lines">
            <div v-if="planLoading" key="deps-loading" class="libci-lifecycle__line">
              <span class="libci-lifecycle__bullet" />
              <span class="libci-lifecycle__text libci-truncate">{{
                t("entity.jobPlan.status.loadingDeps.label")
              }}</span>
            </div>
            <div v-else-if="!plan" key="deps-failed" class="libci-lifecycle__line">
              <span class="libci-lifecycle__bullet" />
              <span class="libci-lifecycle__text libci-truncate">{{
                t("entity.jobPlan.feedback.loadDepsFailed.desc")
              }}</span>
            </div>
            <div v-else key="deps-ready" class="libci-lifecycle__deps">
              <div v-if="jobTags.length" class="libci-lifecycle__line">
                <span class="libci-lifecycle__label">{{ t("base.props.tags") }}</span>
                <Chip v-for="tag in jobTags" :key="`tag-${tag}`" bordered>
                  {{ tag }}
                </Chip>
              </div>
              <div v-if="depChips.length" class="libci-lifecycle__line">
                <NPopover v-for="c in depChips" :key="`${c.direction}-${c.label}`" placement="top" trigger="hover">
                  <template #trigger>
                    <Chip bordered>
                      <template #prefix>
                        <IconLucideArrowDown v-if="c.direction === 'down'" :size="12" />
                        <IconLucideArrowUp v-else :size="12" />
                      </template>
                      {{ c.label }}
                    </Chip>
                  </template>
                  <span class="libci-lifecycle__dep-pop">
                    {{
                      t(
                        c.direction === "down"
                          ? "entity.jobPlan.props.dependsOn.label"
                          : "entity.jobPlan.props.dependedBy.label",
                        { job: c.label },
                      )
                    }}
                  </span>
                  <span class="libci-lifecycle__dep-flags">
                    <Chip v-if="c.relation?.optional" bordered>{{ t("base.props.optional") }}</Chip>
                    <Chip v-if="c.relation?.artifacts" bordered>{{ t("base.props.artifacts") }}</Chip>
                  </span>
                </NPopover>
              </div>
              <div v-if="!depChips.length" class="libci-lifecycle__line">
                <span class="libci-lifecycle__bullet" />
                <span class="libci-lifecycle__text libci-truncate">{{
                  t("entity.jobPlan.empty.noUpstreamDownstream")
                }}</span>
              </div>
            </div>
            <div v-if="queueDuration" key="queued" class="libci-lifecycle__line">
              <NTooltip trigger="hover">
                <template #trigger>
                  <Chip bordered>
                    <template #prefix>
                      <IconLucideHourglass :size="12" />
                    </template>
                    {{ t("entity.job.props.queuedDuration.label", { duration: queueDuration }) }}
                  </Chip>
                </template>
                {{ t("entity.job.status.queued.label", { duration: queueDuration }) }}
              </NTooltip>
            </div>
            <div v-if="attempt?.failureAllowed" key="failure-allowed" class="libci-lifecycle__line">
              <span class="libci-lifecycle__bullet" />
              <span class="libci-lifecycle__text libci-truncate">{{
                t("entity.jobSpec.props.allowFailure.label")
              }}</span>
            </div>
            <div v-if="isManual && !attempt?.manualConfirmedAt" key="manual-wait" class="libci-lifecycle__line">
              <span class="libci-lifecycle__bullet" />
              <span class="libci-lifecycle__text libci-truncate">{{
                t("entity.job.status.waitManualConfirm.label")
              }}</span>
            </div>
            <div v-if="isManual && attempt?.manualConfirmedAt" key="manual-done" class="libci-lifecycle__line">
              <span class="libci-lifecycle__bullet" />
              <span class="libci-lifecycle__text libci-truncate">{{
                t("entity.jobAttempt.props.manualConfirmedBy.desc", { user: attempt.manualConfirmedBy ?? "—" })
              }}</span>
            </div>
          </div>

          <div v-else-if="item.key === 2" class="libci-lifecycle__lines">
            <div v-if="attempt?.runner" key="runner" class="libci-lifecycle__line">
              <RunnerDisplay :runner="attempt.runner" class="libci-lifecycle__object">
                <template #trigger>
                  <Chip bordered tone="primary">
                    <template #prefix>
                      <span :class="{ 'is-enabled': attempt.runner?.enabled }" class="libci-dot" />
                    </template>
                    {{ attempt.runner.name ?? `#${attempt.runner.id}` }}
                  </Chip>
                </template>
              </RunnerDisplay>
              <Chip
                v-for="tag in attempt.runner.tags ?? []"
                :key="`tag-${tag}`"
                :color="autoTagBaseColor(tag)"
                bordered
              >
                {{ tag }}
              </Chip>
              <NTooltip v-if="attempt?.startedAt || attempt?.completedAt" trigger="hover">
                <template #trigger>
                  <Chip bordered>
                    <template #prefix>
                      <IconLucideClock :size="12" />
                    </template>
                    {{ runDurationText }}
                  </Chip>
                </template>
                {{
                  t("entity.jobPlan.props.runRange.label", {
                    startedAt: formatExactTime(attempt?.startedAt),
                    completedAt: attempt?.completedAt ? formatExactTime(attempt.completedAt) : t("cmp.time.running"),
                  })
                }}
              </NTooltip>
            </div>
            <div v-else key="waiting-runner" class="libci-lifecycle__line">
              <span class="libci-lifecycle__bullet" />
              <span class="libci-lifecycle__text libci-truncate">{{ t("entity.job.status.waitingRunner.label") }}</span>
            </div>
          </div>

          <div v-else class="libci-lifecycle__lines">
            <div
              v-if="attempt?.exitCode != null || (attempt?.attempt && attempt.attempt > 1)"
              key="exit"
              class="libci-lifecycle__line"
            >
              <Chip :tone="attempt?.exitCode === 0 ? 'success' : 'danger'"> exit {{ attempt?.exitCode }}</Chip>
              <Chip v-if="attempt?.attempt && attempt.attempt > 1" bordered>
                {{ t("entity.job.props.retryCount.label", { n: attempt.attempt }) }}
              </Chip>
            </div>
            <div v-if="attempt?.failureReason" key="failure" class="libci-lifecycle__line is-failure">
              <span class="libci-lifecycle__failure">{{ attempt.failureReason }}</span>
              <NButton :icon="IconLucideFileText" secondary size="tiny" type="error" @click="viewLog">
                {{ t("feat.projectJobs.action.viewLog.label") }}
              </NButton>
            </div>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<style scoped>
.libci-dot {
  background: var(--libci-color-text-tertiary);
  border-radius: 50%;
  display: inline-block;
  flex: none;
  height: 7px;
  width: 7px;
}

.libci-dot.is-enabled {
  background: var(--libci-color-success);
}

.libci-job-lifecycle {
  padding: var(--space-md);
}

.libci-job-lifecycle__caption {
  font-size: var(--text-sm);
  color: var(--libci-color-text-tertiary);
  margin: var(--space-xs) 0 var(--space-2);
}

.libci-lifecycle {
  margin: var(--space-xs) 0 var(--space-sm);
}

.libci-lifecycle__item {
  position: relative;
  display: grid;
  grid-template-columns: 26px 1fr;
  gap: var(--space-md);
  padding-bottom: var(--space-md);
}

.libci-lifecycle__item:not(:last-child)::before {
  content: "";
  position: absolute;
  left: var(--space-md);
  top: 28px;
  bottom: -1px;
  width: 2px;
  border-radius: 1px;
  background: var(--libci-color-border);
}

.libci-lifecycle__icon {
  position: relative;
  z-index: 1;
  width: 26px;
  height: 26px;
  border-radius: 50%;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
  font-size: var(--text-md);
  color: var(--libci-color-on-fill);
  box-shadow: 0 0 0 2px var(--libci-color-bg-elevated);
}

.libci-lifecycle__icon.is-done {
  background: var(--libci-color-success-fill);
}

.libci-lifecycle__icon.is-active {
  background: var(--libci-color-primary-fill);
  animation: libci-lifecycle-pulse 1.8s ease-out infinite;
}

.libci-lifecycle__icon.is-error {
  background: var(--libci-color-danger-fill);
}

.libci-lifecycle__icon.is-wait {
  background: var(--libci-color-bg-elevated);
  border: 2px solid var(--libci-color-border);
  color: var(--libci-color-text-tertiary);
}

@keyframes libci-lifecycle-pulse {
  0% {
    box-shadow:
      0 0 0 2px var(--libci-color-bg-elevated),
      0 0 0 0 color-mix(in srgb, var(--libci-color-primary) 45%, transparent);
  }

  70% {
    box-shadow:
      0 0 0 2px var(--libci-color-bg-elevated),
      0 0 0 8px color-mix(in srgb, var(--libci-color-primary) 0%, transparent);
  }

  100% {
    box-shadow:
      0 0 0 2px var(--libci-color-bg-elevated),
      0 0 0 0 color-mix(in srgb, var(--libci-color-primary) 0%, transparent);
  }
}

.libci-lifecycle__body {
  min-width: 0;
  padding-top: var(--space-2);
}

.libci-lifecycle__head {
  display: flex;
  align-items: baseline;
  gap: var(--space-sm);
  line-height: 24px;
  min-width: 0;
}

.libci-lifecycle__name {
  flex-shrink: 0;
  font-size: var(--text-md);
  font-weight: 600;
  color: var(--libci-color-text-primary);
}

.libci-lifecycle__time {
  font-weight: 400;
  font-size: var(--text-sm);
  color: var(--libci-color-text-tertiary);
  font-variant-numeric: tabular-nums;
  white-space: nowrap;
}

.libci-lifecycle__time.is-empty {
  opacity: 0.6;
}

.libci-lifecycle__lines {
  display: flex;
  flex-direction: column;
  gap: var(--space-xs);
  margin-top: var(--space-sm);
}

.libci-lifecycle__line {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: var(--space-sm);
  min-height: 26px;
  font-size: var(--text-base);
  color: var(--libci-color-text-secondary);
}

.libci-lifecycle__deps {
  display: flex;
  flex-direction: column;
  gap: var(--space-xs);
}

.libci-lifecycle__label {
  display: inline-flex;
  align-items: center;
  gap: var(--space-2);
  font-size: var(--text-sm);
  color: var(--libci-color-text-tertiary);
  margin-right: var(--space-2);
}

.libci-lifecycle__text {
  color: var(--libci-color-text-secondary);
}

.libci-lifecycle__bullet {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: var(--libci-color-text-tertiary);
  flex-shrink: 0;
  align-self: center;
}

.libci-lifecycle__object {
  flex-shrink: 0;
  min-width: 0;
}

.libci-lifecycle__line.is-failure {
  padding: var(--space-sm) var(--space-sm);
  background: color-mix(in srgb, var(--libci-color-danger) 8%, transparent);
  border: 1px solid color-mix(in srgb, var(--libci-color-danger) 30%, transparent);
  border-radius: var(--radius-md);
}

.libci-lifecycle__line.is-failure .libci-lifecycle__failure {
  flex: 1;
  color: var(--libci-color-danger);
  font-size: var(--text-base);
}
</style>

<!-- NPopover teleports to body, so scoped styles do not apply: global styles + libci- prefix -->
<style>
.libci-lifecycle__dep-pop {
  font-size: var(--text-base);
  color: var(--libci-color-text-primary);
}

.libci-lifecycle__dep-flags {
  display: inline-flex;
  align-items: center;
  gap: var(--space-6);
  vertical-align: middle;
}
</style>
