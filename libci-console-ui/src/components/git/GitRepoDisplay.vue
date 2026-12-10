<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { GitRepoLiteVO } from "@/api/schema";

import { NDescriptionsItem, NPopover } from "naive-ui";
import { computed, h } from "vue";
import { useI18n } from "vue-i18n";
import { useRoute } from "vue-router";
import { useProjectScope } from "@/composables";
import { gitInstanceKindMeta } from "@/components/meta/enums";
import { projectGitRepoPath } from "@/router/projectRoutes";

const props = withDefaults(
  defineProps<{
    repo: GitRepoLiteVO;
    showPath?: boolean;
    link?: boolean;
  }>(),
  { showPath: false, link: true },
);

const { t } = useI18n();
const route = useRoute();
const project = useProjectScope();

// Hidden on the repo's own page, for repos outside the current project, and in cross-project views: the link would
// only reload what is on screen or point at the wrong project scope.
const repoHomePath = computed<string>(() => {
  if (!props.link) {
    return "";
  }
  const fullPath = project.brief?.fullPath;
  const repoId = props.repo.id;
  if (!fullPath || !repoId || project.brief?.id == null || props.repo.projectId !== project.brief.id) {
    return "";
  }
  const onOwnPage = route.name === "git-repo" && route.params.gitRepoId === String(repoId);
  return onOwnPage ? "" : projectGitRepoPath(fullPath, repoId);
});

const brandItem = computed(() => gitInstanceKindMeta(props.repo.instance?.kind));
const brandIcon = computed(() => brandItem.value.icon as Component);
const brandColor = computed(() => brandItem.value.iconColor);

function renderInstanceCell() {
  const inst = props.repo.instance;
  if (!inst) {
    return h("span", {}, props.repo.instanceId ?? "—");
  }
  const item = brandItem.value;
  const icon = item.icon;
  const slug = inst.slug ?? "";
  return h("span", { class: "libci-repo-display-popover__instance" }, [
    h(icon, {
      width: 14,
      height: 14,
      color: item.iconColor,
      style: { flexShrink: "0", marginRight: "4px", verticalAlign: "middle" },
    }),
    h("span", {}, `${inst.name}${slug ? ` (${slug})` : ""}`),
  ]);
}
</script>

<template>
  <NPopover :delay="300" :duration="200" placement="right" style="max-width: var(--popover-max-width)" trigger="hover">
    <template #trigger>
      <slot name="trigger">
        <span class="libci-repo-display">
          <component
            :is="brandIcon"
            :color="brandColor"
            :height="16"
            :width="16"
            style="flex-shrink: 0; margin-right: var(--space-xs); align-self: flex-start"
          />
          <span class="libci-repo-display__labels">
            <span class="libci-truncate">{{ repo.name }}</span>
            <span v-if="showPath && repo.path" class="libci-repo-display__path libci-truncate">{{ repo.path }}</span>
          </span>
        </span>
      </slot>
    </template>

    <div class="libci-repo-display-popover">
      <div class="libci-pop-header">
        <component :is="brandIcon" :color="brandColor" :height="16" :width="16" style="flex-shrink: 0" />
        <span class="libci-repo-display-popover__title libci-truncate">{{ repo.name }}</span>
        <span v-if="repoHomePath" class="libci-repo-display-popover__link">
          <RouterLink :to="repoHomePath">{{ t("feat.projectGitRepoHome.actions.enter") }}</RouterLink>
        </span>
      </div>
      <DescGroup :columns="1">
        <NDescriptionsItem :label="t('base.props.id')">
          <CopyableText :value="String(repo.id)" mono />
        </NDescriptionsItem>
        <NDescriptionsItem :label="t('base.props.name')">
          {{ repo.name }}
        </NDescriptionsItem>
        <NDescriptionsItem :label="t('base.props.path')">
          <CopyableText :value="repo.path" mono />
        </NDescriptionsItem>
        <NDescriptionsItem :label="t('base.props.instance')">
          <component :is="renderInstanceCell()" />
        </NDescriptionsItem>
      </DescGroup>
    </div>
  </NPopover>
</template>

<style scoped>
.libci-repo-display {
  align-items: flex-start;
  cursor: default;
  display: inline-flex;
  line-height: 20px;
  max-width: 100%;
  vertical-align: top;
}

.libci-repo-display__labels {
  display: flex;
  flex-direction: column;
  gap: 2px;
  min-width: 0;
}

.libci-repo-display__path {
  color: var(--libci-color-text-tertiary);
  font-size: var(--text-sm);
}
</style>

<style>
/* NPopover content teleports to body and the instance cell is built with h(): scoped styles cannot reach either. */
.libci-repo-display-popover {
  min-width: 240px;
}

.libci-repo-display-popover__title {
  font-size: var(--text-md);
  font-weight: 600;
}

.libci-repo-display-popover__link {
  flex-shrink: 0;
  font-size: var(--text-sm);
  margin-left: auto;
  padding-left: var(--space-sm);
}

.libci-repo-display-popover__link a {
  color: var(--libci-color-primary);
  text-decoration: none;
}

.libci-repo-display-popover__link a:hover {
  text-decoration: underline;
}

.libci-repo-display-popover__instance {
  color: var(--libci-color-text-primary);
  font-size: var(--text-base);
}
</style>
