<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { ProjectLiteVO } from "@/api/schema";

import { computed } from "vue";
import { useI18n } from "vue-i18n";
import IconMdiStar from "~icons/mdi/star";
import IconMdiStarOutline from "~icons/mdi/star-outline";
import { ENUMS } from "@/components/meta/enums";
import { starActionLabel } from "@/components/project/starActionLabel";
import { projectHomePath } from "@/router/projectRoutes";

export type ProjectCardData = ProjectLiteVO & { starred?: boolean };

const props = withDefaults(
  defineProps<{
    project: ProjectCardData;
    pinned?: boolean;
    pinDisabled?: boolean;
    elevated?: boolean;
  }>(),
  {
    pinned: false,
    pinDisabled: false,
    elevated: false,
  },
);

const emit = defineEmits<{
  (e: "open", project: ProjectCardData): void;
  (e: "star", project: ProjectCardData): void;
  (e: "pin", project: ProjectCardData): void;
}>();

const { t } = useI18n();

const homePath = computed(() => (props.project.fullPath ? projectHomePath(props.project.fullPath) : ""));

const roleText = computed(() => {
  const roles = props.project.membership?.roles;
  if (!roles || !roles.length) {
    return "";
  }
  return roles.map(r => ENUMS.projectRole[r]?.label() ?? r).join(", ");
});

const pinTooltip = computed(() =>
  props.pinned ? t("feat.home.projects.action.unpin.label") : t("feat.home.projects.action.pin.label"),
);
</script>

<template>
  <div
    :class="{ 'is-pinned': pinned, 'is-elevated': elevated, 'is-archived': project.archived }"
    class="libci-project-card libci-card"
  >
    <NThing class="libci-thing">
      <template #avatar>
        <div class="libci-card__avatar">
          <AvatarView
            :id="project.id ?? 0"
            :name="project.name ?? project.fullPath"
            :size="46"
            :version="project.avatarRevision"
            kind="project"
          />
          <NButton
            :aria-label="starActionLabel(project.starred, t)"
            :aria-pressed="project.starred"
            :class="{ 'is-starred': project.starred }"
            :title="starActionLabel(project.starred, t)"
            class="libci-card__star"
            quaternary
            @click="emit('star', project)"
          >
            <IconMdiStar v-if="project.starred" :size="12" />
            <IconMdiStarOutline v-else :size="12" />
          </NButton>
        </div>
      </template>

      <template #header>
        <div class="libci-card__title-row">
          <RouterLink :title="project.name" :to="homePath" class="libci-card__name libci-truncate">
            {{ project.name }}
          </RouterLink>
          <EnumDisplay v-if="project.visibility" :options="ENUMS.visibility" :value="project.visibility" size="small" />
        </div>
      </template>

      <template #header-extra>
        <div class="libci-card__actions">
          <ProjectPinButton
            :disabled="pinDisabled"
            :pinned="pinned"
            :title="pinTooltip"
            @toggle="emit('pin', project)"
          />
        </div>
      </template>

      <template #description>
        <div class="libci-card__subrow">
          <span :title="project.fullPath" class="libci-card__path libci-truncate">
            {{ project.fullPath }}
          </span>
          <Chip v-if="project.archived" class="libci-project-card__badge" size="tiny" tone="warning">
            {{ t("base.status.archived") }}
          </Chip>
        </div>
      </template>

      <p class="libci-card__desc">
        {{ project.description || "" }}
      </p>

      <template #footer>
        <div class="libci-card__footer">
          <span v-if="roleText" :title="roleText" class="libci-project-card__role libci-truncate">{{ roleText }}</span>
          <NButton class="libci-card__enter" size="small" tertiary @click="emit('open', project)">
            {{ t("feat.home.projects.enter") }}
          </NButton>
        </div>
      </template>
    </NThing>
  </div>
</template>

<style scoped>
/* Naive's thing root keeps min-width:auto; long names/paths otherwise burst the card track. */
.libci-project-card :deep(.n-thing) {
  flex: 1 1 auto;
  min-height: 0;
  min-width: 0;
}

/* Naive's header wrapper keeps min-width:auto; long names would push the header past the card. */
.libci-project-card :deep(.n-thing-header-wrapper),
.libci-project-card :deep(.n-thing-header__title) {
  min-width: 0;
}

.libci-project-card__badge {
  flex: 0 0 auto;
}

.libci-project-card__role {
  color: var(--libci-color-text-tertiary);
  font-size: var(--text-sm);
  min-width: 0;
}

/* Archived projects are read-only: the name drops to the secondary color to differ from active projects */
.libci-project-card.is-archived .libci-card__name {
  color: var(--libci-color-text-secondary);
}
</style>
