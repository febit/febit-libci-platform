<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import IconLucideGitBranch from "~icons/lucide/git-branch";
import { useProjectScope, useProjectStar } from "@/composables";
import { ENUMS } from "@/components/meta/enums";
import { starActionLabel } from "@/components/project/starActionLabel";

const { t } = useI18n();
const project = useProjectScope();

const { toggle: toggleStar } = useProjectStar();
const starTitle = computed(() => starActionLabel(project.brief?.starred, t));
</script>

<template>
  <header v-if="project.brief">
    <NThing class="project-home__header">
      <template #avatar>
        <AvatarView
          :id="project.brief.id ?? 0"
          :name="project.brief.name ?? project.brief.fullPath"
          :size="52"
          :version="project.brief.avatarRevision"
          kind="project"
        />
      </template>

      <template #header>
        <div class="project-home__header-titleline">
          <h2 :class="{ 'is-archived': project.brief.archived }" class="project-home__header-name">
            {{ project.brief.name ?? project.brief.fullPath }}
          </h2>
          <EnumDisplay :options="ENUMS.visibility" :value="project.brief.visibility" size="small" />
          <Chip v-if="project.brief.archived" :round="false" bordered size="small" tone="warning">
            {{ t("base.status.archived") }}
          </Chip>
        </div>
      </template>

      <template #header-extra>
        <ProjectStarButton :starred="project.brief.starred" :title="starTitle" @toggle="toggleStar(project.brief)" />
      </template>

      <template #description>
        <p class="project-home__header-path">
          <IconLucideGitBranch />
          <span>{{ project.brief.fullPath }}</span>
        </p>
      </template>
    </NThing>
  </header>
</template>

<style scoped>
.project-home__header :deep(.n-thing-avatar) {
  margin-right: var(--space-md);
}

.project-home__header-titleline {
  display: flex;
  align-items: center;
  gap: var(--space-sm);
  flex-wrap: wrap;
}

.project-home__header-name {
  margin: 0;
  font-size: var(--text-20);
  font-weight: 600;
}

.project-home__header-name.is-archived {
  color: var(--libci-color-text-secondary);
}

.project-home__header-path {
  display: flex;
  align-items: center;
  gap: var(--space-xs);
  margin: var(--space-xs) 0 0;
  font-size: var(--text-base);
  color: var(--libci-color-text-tertiary);
}

.project-home__header-path svg {
  width: 14px;
  height: 14px;
}

/* The inner svg carries no parent scope id: this rule needs :deep. */
.project-home__header .libci-star-btn {
  width: 24px;
  height: 24px;
}

.project-home__header :deep(.libci-star-btn svg) {
  width: 18px;
  height: 18px;
}
</style>
