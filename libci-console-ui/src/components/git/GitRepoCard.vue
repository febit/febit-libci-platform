<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { DropdownOption } from "naive-ui";
import { NDropdown, NThing } from "naive-ui";
import type { Component } from "vue";
import { computed, h } from "vue";
import type { GitRepoCardData } from "@/api/schema";
import { useI18n } from "vue-i18n";
import IconLucideArchive from "~icons/lucide/archive";
import IconLucideArchiveRestore from "~icons/lucide/archive-restore";
import IconLucideCopy from "~icons/lucide/copy";
import IconLucideEllipsisVertical from "~icons/lucide/ellipsis-vertical";
import IconLucideUnlink from "~icons/lucide/unlink";
import IconMdiStar from "~icons/mdi/star";
import IconMdiStarOutline from "~icons/mdi/star-outline";
import { useProjectScope } from "@/composables";
import { starActionLabel } from "@/components/project/starActionLabel";
import { useCopyClipboard } from "@/shared/composables/useCopyClipboard";
import { gitInstanceKindMeta } from "@/components/meta/enums";
import { ProjScope } from "@/domain/project-scopes";
import { projectGitRepoPath } from "@/router/projectRoutes";
import Chip from "@/shared/components/ui/Chip.vue";

const props = withDefaults(
  defineProps<{
    repo: GitRepoCardData;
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
  (e: "open", repo: GitRepoCardData): void;
  (e: "star", repo: GitRepoCardData): void;
  (e: "pin", repo: GitRepoCardData): void;
  (e: "unbind", repo: GitRepoCardData): void;
  (e: "archive", repo: GitRepoCardData): void;
  (e: "unarchive", repo: GitRepoCardData): void;
}>();

const { t } = useI18n();
const project = useProjectScope();
const { copy } = useCopyClipboard();
const canManage = computed(() => !project.brief?.archived && project.can(ProjScope.GitRepoManageIntegration));

const brandItem = computed(() => gitInstanceKindMeta(props.repo.instance?.kind));
const brandIcon = computed(() => brandItem.value.icon as Component);
const brandColor = computed(() => brandItem.value.iconColor);

const repoHomePath = computed<string>(() => {
  const fullPath = project.brief?.fullPath;
  return fullPath ? projectGitRepoPath(fullPath, props.repo.id) : "";
});

const pinTooltip = computed(() =>
  props.pinned ? t("feat.projectGitRepos.action.unpin.label") : t("feat.projectGitRepos.action.pin.label"),
);

const menuOptions = computed<DropdownOption[]>(() => {
  const options: DropdownOption[] = [
    { key: "copy-id", label: t("feat.projectGitRepos.action.copyId.label"), icon: () => h(IconLucideCopy) },
  ];
  if (canManage.value) {
    if (props.repo.archived) {
      options.push({
        key: "unarchive",
        label: t("feat.projectGitRepos.action.unarchive.label"),
        icon: () => h(IconLucideArchiveRestore),
      });
    } else {
      options.push({
        key: "archive",
        label: t("base.action.archive.label"),
        icon: () => h(IconLucideArchive),
      });
    }
    options.push({ key: "unbind", label: t("entity.gitRepo.action.unbind.label"), icon: () => h(IconLucideUnlink) });
  }
  return options;
});

function onSelect(key: string | number): void {
  if (key === "copy-id") {
    void copy(String(props.repo.id));
  } else if (key === "archive") {
    emit("archive", props.repo);
  } else if (key === "unarchive") {
    emit("unarchive", props.repo);
  } else if (key === "unbind") {
    emit("unbind", props.repo);
  }
}
</script>

<template>
  <div
    :class="{ 'is-pinned': pinned, 'is-elevated': elevated, 'is-archived': repo.archived }"
    class="libci-repo-card libci-card"
  >
    <NThing class="libci-thing">
      <template #avatar>
        <div class="libci-card__avatar">
          <span :style="{ color: brandColor }" class="libci-repo-card__brand">
            <component :is="brandIcon" :size="24" />
          </span>
          <NButton
            :aria-label="starActionLabel(repo.starred, t)"
            :aria-pressed="repo.starred"
            :class="{ 'is-starred': repo.starred }"
            :title="starActionLabel(repo.starred, t)"
            class="libci-card__star"
            quaternary
            @click="emit('star', repo)"
          >
            <IconMdiStar v-if="repo.starred" :size="12" />
            <IconMdiStarOutline v-else :size="12" />
          </NButton>
        </div>
      </template>

      <template #header>
        <div class="libci-card__title-row">
          <RouterLink :title="repo.name ?? repo.path" :to="repoHomePath" class="libci-card__name libci-truncate">
            {{ repo.name ?? repo.path }}
          </RouterLink>
          <Chip v-if="repo.archived" :round="false" bordered class="libci-repo-card__badge" size="tiny" tone="warning">
            {{ t("base.status.archived") }}
          </Chip>
        </div>
      </template>

      <template #header-extra>
        <div class="libci-card__actions">
          <ProjectPinButton :disabled="pinDisabled" :pinned="pinned" :title="pinTooltip" @toggle="emit('pin', repo)" />
          <NDropdown :options="menuOptions" @select="onSelect">
            <NButton
              :aria-label="t('base.action.more.label')"
              :title="t('base.action.more.label')"
              class="libci-card__more"
              quaternary
            >
              <IconLucideEllipsisVertical :size="18" />
            </NButton>
          </NDropdown>
        </div>
      </template>

      <template #description>
        <div class="libci-card__subrow">
          <span :title="repo.path" class="libci-card__path libci-truncate">{{ repo.path }}</span>
          <span v-if="repo.instance" :title="repo.instance.name" class="libci-repo-card__instance libci-truncate">
            {{ repo.instance.name }}
          </span>
        </div>
      </template>

      <p class="libci-card__desc">
        {{ repo.description || "" }}
      </p>

      <template #footer>
        <div class="libci-card__footer">
          <NButton class="libci-card__enter" size="small" tertiary @click="emit('open', repo)">
            {{ t("feat.projectGitRepoHome.actions.enter") }}
          </NButton>
        </div>
      </template>
    </NThing>
  </div>
</template>

<style scoped>
/* Naive's thing root keeps min-width:auto; long names/paths otherwise burst the card track. */
.libci-repo-card :deep(.n-thing) {
  flex: 1 1 auto;
  min-height: 0;
  min-width: 0;
}

/* Naive's header wrapper keeps min-width:auto; long names would push the header past the card. */
.libci-repo-card :deep(.n-thing-header-wrapper),
.libci-repo-card :deep(.n-thing-header__title) {
  min-width: 0;
}

.libci-repo-card__brand {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 46px;
  height: 46px;
  padding: 0;
  border: none;
  border-radius: var(--radius-lg);
  background: var(--libci-color-primary-soft);
  font: inherit;
  color: inherit;
}

.libci-repo-card.is-archived .libci-card__name {
  color: var(--libci-color-text-tertiary);
}

.libci-repo-card__badge {
  flex: 0 0 auto;
}

.libci-repo-card__instance {
  flex: 0 1 auto;
  min-width: 0;
  font-size: var(--text-sm);
  color: var(--libci-color-text-tertiary);
}

/* "More" action in the card header actions, matching the pin button metrics. */
.libci-card__more {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex: 0 0 auto;
  width: 24px;
  height: 24px;
  padding: 0;
  border: none;
  background: transparent;
  border-radius: var(--radius-lg);
  cursor: pointer;
  color: var(--libci-color-text-tertiary);
  transition:
    color var(--ease-standard),
    background var(--ease-standard);
}

.libci-card__more:hover {
  background: var(--libci-color-bg-subtle);
  color: var(--libci-color-text-secondary);
}
</style>
