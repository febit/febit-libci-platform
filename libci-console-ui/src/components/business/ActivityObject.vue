<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { Component } from "vue";
import { computed, h, useAttrs } from "vue";
import type { ProjectActivityObjectType, ProjectActivityVO } from "@/api/schema";
import { NDescriptions, NDescriptionsItem, NPopover } from "naive-ui";
import { RouterLink } from "vue-router";
import IconLucideBox from "~icons/lucide/box";
import IconLucideFolderGit2 from "~icons/lucide/folder-git-2";
import IconLucidePlay from "~icons/lucide/play";
import IconLucideServer from "~icons/lucide/server";
import IconLucideUsers from "~icons/lucide/users";
import IconLucideVariable from "~icons/lucide/variable";
import IconLucideWaypoints from "~icons/lucide/waypoints";
import IconLucideWebhook from "~icons/lucide/webhook";
import { enumLabel, ENUMS } from "@/components/meta/enums";
import { projectGitRepoPath, projectPipelinePath } from "@/router/projectRoutes";

// NPopover root teleports, so external class/title must be forwarded to the trigger cell manually.
defineOptions({ inheritAttrs: false });
const props = withDefaults(
  defineProps<{
    row: ProjectActivityVO;
    fullPath?: string | null;
    showIcon?: boolean;
    iconOnly?: boolean;
  }>(),
  { fullPath: null, showIcon: true, iconOnly: false },
);

const attrs = useAttrs();

const OBJECT_TYPE_ICONS: Record<ProjectActivityObjectType, Component> = {
  PROJECT: IconLucideBox,
  PIPELINE: IconLucideWaypoints,
  JOB: IconLucidePlay,
  MEMBER: IconLucideUsers,
  VARIABLE: IconLucideVariable,
  GIT_REPO: IconLucideFolderGit2,
  RUNNER: IconLucideServer,
  WEBHOOK: IconLucideWebhook,
};

function objectTypeLabel(type?: string): string {
  return enumLabel(ENUMS.activityObjectType, type ?? "", "");
}

function snapshotText(row: ProjectActivityVO, key: string): string | null {
  const data = row.data as Record<string, unknown> | null | undefined;
  if (!data || !(key in data)) {
    return null;
  }
  const v = data[key];
  if (v == null) {
    return null;
  }
  if (typeof v === "string") {
    return v || null;
  }
  if (typeof v === "number" || typeof v === "boolean") {
    return String(v);
  }
  return null;
}

const { t } = useI18n();

const objectType = computed<ProjectActivityObjectType | null>(() =>
  props.row.objectType ? (props.row.objectType as ProjectActivityObjectType) : null,
);
const icon = computed<Component | null>(() => (objectType.value ? OBJECT_TYPE_ICONS[objectType.value] : null));
const iconColor = computed<string | undefined>(() =>
  objectType.value ? ENUMS.activityObjectType[objectType.value]?.color : undefined,
);
// Same fallback as the audit table: an unnamed object shows its id instead of a blank cell.
const label = computed<string>(() => props.row.objectLabel ?? props.row.objectId ?? "");

const NAVIGABLE_PATH: Partial<Record<ProjectActivityObjectType, (fullPath: string, id: string) => string>> = {
  PIPELINE: projectPipelinePath,
  GIT_REPO: projectGitRepoPath,
};

const objectPath = computed<string>(() => {
  const fullPath = props.fullPath;
  const id = props.row.objectId;
  const build = objectType.value ? NAVIGABLE_PATH[objectType.value] : undefined;
  if (!build || !fullPath || !id) {
    return "";
  }
  return build(fullPath, id);
});
const isNavigable = computed(() => objectPath.value !== "");

function renderObject() {
  const to = objectPath.value;
  if (to !== "") {
    return h(
      RouterLink,
      {
        to,
        class: "libci-activity-object libci-truncate libci-activity-object--link",
      },
      { default: () => label.value },
    );
  }
  return h("span", { class: "libci-activity-object libci-truncate", title: label.value }, label.value);
}

const DETAIL_DATA_LABEL_KEYS: Record<string, { labelKey: string; mono?: boolean }> = {
  pipelineName: { labelKey: "entity.projectActivity.props.pipeline.label" },
  pipelineIid: { labelKey: "entity.projectActivity.props.pipelineIid.label" },
  jobName: { labelKey: "entity.projectActivity.props.job.label" },
  jobIid: { labelKey: "entity.projectActivity.props.jobIid.label" },
  stage: { labelKey: "entity.projectActivity.props.stage.label" },
  branch: { labelKey: "entity.projectActivity.props.branch.label" },
  repoPath: { labelKey: "entity.projectActivity.props.gitRepo.label", mono: true },
  key: { labelKey: "entity.projectActivity.props.variable.label", mono: true },
  member: { labelKey: "entity.projectActivity.props.member.label" },
  memberId: { labelKey: "entity.projectActivity.props.memberId.label", mono: true },
  runnerName: { labelKey: "entity.projectActivity.props.runner.label" },
  runnerId: { labelKey: "entity.projectActivity.props.runnerId.label", mono: true },
};

// Sequence numbers read as `#N` wherever they appear, never as bare digits.
const IID_FIELDS = new Set(["pipelineIid", "jobIid"]);

/** The object column shows the sequence number the rest of the UI uses, not the global row id. */
function sequenceLabel(row: ProjectActivityVO): string | null {
  for (const field of ["pipelineIid", "jobIid"]) {
    const v = snapshotText(row, field);
    if (v != null) {
      return `#${v}`;
    }
  }
  const label = row.objectLabel;
  return label && /^#\d+$/.test(label) ? label : null;
}

const detailRows = computed(() => {
  const rows: Array<{ key: string; label: string; value: string; mono?: boolean }> = [];
  const row = props.row;
  const type = objectTypeLabel(row.objectType);
  if (type) {
    rows.push({ key: "type", label: t("entity.projectActivity.props.objectType.label"), value: type });
  }
  if (row.objectId) {
    const iidLabel = sequenceLabel(row);
    if (iidLabel) {
      rows.push({
        key: "objectId",
        label: t("entity.projectActivity.props.objectId.label"),
        value: iidLabel,
        mono: true,
      });
    } else {
      rows.push({
        key: "objectId",
        label: t("entity.projectActivity.props.objectId.label"),
        value: row.objectId,
        mono: true,
      });
    }
  }
  for (const [field, spec] of Object.entries(DETAIL_DATA_LABEL_KEYS)) {
    const v = snapshotText(row, field);
    if (v != null) {
      const value = IID_FIELDS.has(field) ? `#${v}` : v;
      rows.push({ key: field, label: t(spec.labelKey), value, mono: spec.mono });
    }
  }
  return rows;
});

const hasDetails = computed(() => detailRows.value.length > 0);
</script>

<template>
  <NPopover
    :delay="300"
    :disabled="!row.objectLabel && !row.objectId"
    :duration="200"
    placement="right"
    style="max-width: var(--popover-max-width)"
    trigger="hover"
  >
    <template #trigger>
      <span :class="attrs.class" :title="label" class="libci-activity-object-cell">
        <component
          :is="icon"
          v-if="(showIcon || iconOnly) && icon"
          :style="iconColor ? { color: iconColor } : undefined"
          class="libci-activity-object-icon"
        />
        <component :is="renderObject()" v-if="!iconOnly" />
      </span>
    </template>

    <div class="libci-activity-object-pop">
      <div class="libci-pop-header">
        <component
          :is="icon"
          v-if="(showIcon || iconOnly) && icon"
          :style="iconColor ? { color: iconColor } : undefined"
          class="libci-activity-object-icon"
        />
        <span class="libci-activity-object-pop__title libci-truncate">{{ label }}</span>
        <span v-if="isNavigable" class="libci-activity-object-pop__link">
          <RouterLink :to="objectPath">{{ t("feat.projectActivities.action.view.label") }}</RouterLink>
        </span>
      </div>
      <NDescriptions v-if="hasDetails" :columns="1" bordered label-placement="left" size="small">
        <NDescriptionsItem v-for="item in detailRows" :key="item.key" :label="item.label">
          <CopyableText v-if="item.mono" :value="item.value" mono />
          <span v-else>{{ item.value }}</span>
        </NDescriptionsItem>
      </NDescriptions>
    </div>
  </NPopover>
</template>

<style scoped>
.libci-activity-object-cell {
  display: inline-flex;
  align-items: center;
  justify-content: flex-start;
  gap: var(--space-6);
  min-width: 0;
  max-width: 100%;
  cursor: default;
}

.libci-activity-object-icon {
  flex-shrink: 0;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 14px; /* Fixed width keeps icons left-aligned across rows */
  font-size: var(--text-md);
  line-height: 1;
}

/* Only the link variant is scoped here; the base .libci-activity-object class must stay global. */
.libci-activity-object--link {
  color: var(--libci-color-primary);
  text-decoration: none;
  cursor: pointer;
}

.libci-activity-object--link:hover {
  text-decoration: underline;
}
</style>

<!-- NPopover teleports to body, so scoped styles do not apply: global styles + libci- prefix -->
<style>
.libci-activity-object-pop {
  min-width: 240px;
}

.libci-activity-object-pop__title {
  flex: 1;
  min-width: 0;
  font-weight: 600;
  font-size: var(--text-md);
}

.libci-activity-object-pop__link {
  flex-shrink: 0;
}

.libci-activity-object-pop__link a {
  color: var(--libci-color-primary);
  text-decoration: none;
  font-size: var(--text-sm);
}

.libci-activity-object-pop__link a:hover {
  text-decoration: underline;
}
</style>
