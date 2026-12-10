<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { SortableEvent } from "sortablejs";
import type { ComponentPublicInstance } from "vue";
import { computed, ref, watch } from "vue";
import type { SwitcherRow, SwitcherTab } from "@/composables";
import { useProjectSwitcher } from "@/composables";
import { useSortable } from "@vueuse/integrations/useSortable";
import { NButton, NPopover, NRadioButton, NRadioGroup } from "naive-ui";
import { useI18n } from "vue-i18n";
import { useRouter } from "vue-router";
import IconLucideChevronDown from "~icons/lucide/chevron-down";
import IconLucideGripVertical from "~icons/lucide/grip-vertical";
import WidgetState from "@/components/ui/WidgetState.vue";
import { starActionLabel } from "@/components/project/starActionLabel";
import Chip from "@/shared/components/ui/Chip.vue";
import { projectHomePath } from "@/router/projectRoutes";
import { useProjectStore } from "@/stores/project";

defineProps<{ projectName: string }>();

const { t } = useI18n();
const router = useRouter();
const projectStore = useProjectStore();

const show = ref(false);
const {
  currentFullPath,
  query,
  loading,
  error,
  tab,
  pinnedRows,
  otherRows,
  starRows,
  load,
  togglePin,
  toggleStar,
  reorder,
} = useProjectSwitcher();

const currentAvatarRevision = computed(() => projectStore.brief?.avatarRevision);
const currentProjectId = computed(() => projectStore.brief?.id ?? 0);
const currentProjectArchived = computed(() => projectStore.brief?.archived === true);

// Reorder only when no filter or search is active: submitting the list must never drop hidden items.
const pinnedReorderable = computed(
  () => tab.value === "all" && pinnedRows.value.length > 0 && query.value.trim() === "",
);

const groups = computed<{ title: string; rows: SwitcherRow[]; base: number; reorderable: boolean }[]>(() => {
  if (tab.value === "star") {
    return [{ title: t("cmp.topbar.projectSwitch.groupStar"), rows: starRows.value, base: 0, reorderable: false }];
  }
  const list: { title: string; rows: SwitcherRow[]; base: number; reorderable: boolean }[] = [];
  if (pinnedRows.value.length > 0) {
    list.push({
      title: t("cmp.topbar.projectSwitch.groupPinned"),
      rows: pinnedRows.value,
      base: 0,
      reorderable: pinnedReorderable.value,
    });
  }
  list.push({
    title: t("cmp.topbar.projectSwitch.groupAll"),
    rows: otherRows.value,
    base: pinnedRows.value.length,
    reorderable: false,
  });
  return list;
});

const flatRows = computed<SwitcherRow[]>(() =>
  tab.value === "star" ? starRows.value : [...pinnedRows.value, ...otherRows.value],
);
const active = ref(0);

function resetActive() {
  active.value = 0;
}

// Filtering can shrink the list under the highlighted index, which silently kills Enter and the highlight.
watch([flatRows, query], () => {
  active.value = Math.min(active.value, Math.max(flatRows.value.length - 1, 0));
});

function open(row: SwitcherRow) {
  show.value = false;
  void router.push(projectHomePath(row.fullPath));
}

function onKeydown(e: KeyboardEvent) {
  if (flatRows.value.length === 0) {
    return;
  }
  if (e.key === "ArrowDown") {
    e.preventDefault();
    active.value = Math.min(active.value + 1, flatRows.value.length - 1);
  } else if (e.key === "ArrowUp") {
    e.preventDefault();
    active.value = Math.max(active.value - 1, 0);
  } else if (e.key === "Enter") {
    e.preventDefault();
    const row = flatRows.value[active.value];
    if (row) {
      open(row);
    }
  } else if (e.key === "Escape") {
    show.value = false;
  }
}

function onShow(v: boolean) {
  show.value = v;
  if (v) {
    resetActive();
    load();
  }
}

function setTab(next: SwitcherTab) {
  tab.value = next;
  resetActive();
}

const isCurrent = (row: SwitcherRow) => row.fullPath === currentFullPath.value;

const pinnedListEl = ref<HTMLElement | null>(null);

function setPinnedEl(el: Element | ComponentPublicInstance | null) {
  pinnedListEl.value = (el as HTMLElement | null) ?? null;
}

useSortable(pinnedListEl, pinnedRows, {
  handle: ".libci-project-switcher__drag-handle",
  draggable: ".libci-project-switcher__row",
  watchElement: true,
  onUpdate: () => {},
  animation: 160,
  ghostClass: "libci-project-switcher--ghost",
  chosenClass: "libci-project-switcher--chosen",
  dragClass: "libci-project-switcher--drag",
  onEnd: (evt: SortableEvent) => {
    const { oldIndex, newIndex } = evt;
    if (oldIndex == null || newIndex == null || oldIndex === newIndex) {
      return;
    }
    const ids = pinnedRows.value.map(r => r.id).filter((id): id is number => id != null);
    const [moved] = ids.splice(oldIndex, 1);
    if (moved == null) {
      return;
    }
    ids.splice(newIndex, 0, moved);
    void reorder(ids);
  },
});
</script>

<template>
  <NPopover :show="show" :show-arrow="false" placement="bottom-start" raw trigger="click" @update:show="onShow">
    <template #trigger>
      <NButton :title="t('cmp.topbar.projectSwitch.title')" class="libci-project-switcher-trigger" quaternary>
        <AvatarView
          :id="currentProjectId"
          :name="projectName"
          :size="20"
          :version="currentAvatarRevision"
          kind="project"
        />
        <span class="libci-project-switcher-trigger__name libci-truncate">{{ projectName }}</span>
        <Chip v-if="currentProjectArchived" :round="false" bordered size="tiny" tone="warning">
          {{ t("base.status.archived") }}
        </Chip>
        <IconLucideChevronDown class="libci-project-switcher-trigger__caret" />
      </NButton>
    </template>

    <div class="libci-project-switcher" @keydown="onKeydown">
      <div class="libci-project-switcher__bar">
        <div class="libci-project-switcher__search">
          <KeywordsSearch v-model="query" size="small" width="100%" />
        </div>
        <NRadioGroup :value="tab" size="small" @update:value="(v: string) => setTab(v as SwitcherTab)">
          <NRadioButton value="all">
            {{ t("cmp.topbar.projectSwitch.tabAll") }}
          </NRadioButton>
          <NRadioButton value="star">
            {{ t("cmp.topbar.projectSwitch.tabStar") }}
          </NRadioButton>
        </NRadioGroup>
      </div>

      <div class="libci-project-switcher__list">
        <div v-if="error" class="libci-project-switcher__empty">
          <WidgetState
            :error="error"
            :message="t('cmp.topbar.projectSwitch.loadFailed')"
            :retry="load"
            center
            kind="error"
          />
        </div>
        <div v-else-if="loading && flatRows.length === 0" class="libci-project-switcher__empty">
          <WidgetState :message="t('cmp.topbar.projectSwitch.loading')" center kind="loading" />
        </div>
        <div v-else-if="flatRows.length === 0" class="libci-project-switcher__empty">
          <WidgetState :message="t('cmp.topbar.projectSwitch.empty')" center kind="empty" />
        </div>

        <template v-for="(grp, gi) in groups" :key="gi">
          <div class="libci-project-switcher__group-title">
            {{ grp.title }}
          </div>
          <div :ref="grp.reorderable ? setPinnedEl : undefined" class="libci-project-switcher__group">
            <div
              v-for="(row, i) in grp.rows"
              :key="row.id"
              :class="[
                {
                  'is-active': active === grp.base + i,
                  'is-current': isCurrent(row),
                  'is-archived': row.archived,
                  'libci-project-switcher__row--pinned': grp.reorderable,
                },
              ]"
              class="libci-project-switcher__row"
              @click="open(row)"
              @mousemove="active = grp.base + i"
            >
              <NButton
                v-if="grp.reorderable"
                :aria-label="t('feat.home.projects.dragHandle.label')"
                :title="t('feat.home.projects.dragHandle.label')"
                class="libci-project-switcher__drag-handle"
                quaternary
                @click.stop
              >
                <IconLucideGripVertical />
              </NButton>
              <ProjectStarButton
                :starred="row.starred"
                :title="starActionLabel(row.starred, t)"
                @toggle="toggleStar(row)"
              />
              <div class="libci-project-switcher__main">
                <div class="libci-project-switcher__name">
                  <span class="libci-truncate">{{ row.name || row.fullPath }}</span>
                  <Chip v-if="row.archived" :round="false" bordered size="tiny" tone="warning">
                    {{ t("base.status.archived") }}
                  </Chip>
                </div>
                <div class="libci-project-switcher__path libci-truncate">
                  {{ row.fullPath }}
                </div>
              </div>
              <div class="libci-project-switcher__actions">
                <ProjectPinButton
                  :pinned="row.pinned"
                  :title="
                    row.pinned ? t('feat.home.projects.action.unpin.label') : t('feat.home.projects.action.pin.label')
                  "
                  @toggle="togglePin(row)"
                />
              </div>
            </div>
          </div>
        </template>
      </div>
    </div>
  </NPopover>
</template>

<!-- NPopover content is teleported to body, so scoped styles do not apply: these styles must stay global -->
<style>
.libci-project-switcher {
  width: 360px;
  display: flex;
  flex-direction: column;
  max-height: 60vh;
  background: var(--libci-color-surface-bg);
  border: 1px solid var(--libci-color-border);
  border-radius: var(--radius-lg);
  box-shadow: var(--libci-color-shadow-md);
  overflow: hidden;
}

.libci-project-switcher__bar {
  display: flex;
  align-items: center;
  gap: var(--space-sm);
  padding: var(--space-10);
  border-bottom: 1px solid var(--libci-color-border);
}

.libci-project-switcher__search {
  flex: 1;
  min-width: 0;
}

.libci-project-switcher__list {
  flex: 1;
  overflow-y: auto;
  padding: var(--space-xs) 0;
}

.libci-project-switcher__group-title {
  padding: var(--space-6) var(--space-md);
  font-size: var(--text-sm);
  font-weight: 600;
  color: var(--libci-color-text-tertiary);
}

.libci-project-switcher__row {
  position: relative;
  display: flex;
  align-items: center;
  gap: var(--space-6);
  padding: var(--space-sm) var(--space-md) var(--space-sm) var(--space-20);
  cursor: pointer;
}

.libci-project-switcher__row:hover,
.libci-project-switcher__row.is-active {
  background: var(--libci-color-bg-subtle);

  --libci-pin-reveal: 1;
}

.libci-project-switcher__row.is-current .libci-project-switcher__name {
  color: var(--libci-color-primary);
}

.libci-project-switcher__row.is-current::after {
  content: "";
  position: absolute;
  left: 0;
  top: var(--space-6);
  bottom: var(--space-6);
  width: 3px;
  border-radius: 0 var(--radius-sm) var(--radius-sm) 0;
  background: linear-gradient(180deg, var(--libci-color-primary), var(--libci-color-primary-hover));
}

.libci-project-switcher__main {
  flex: 1;
  min-width: 0;
}

.libci-project-switcher__name {
  display: flex;
  align-items: center;
  gap: var(--space-2);
  min-width: 0;
  font-size: var(--text-md);
  color: var(--libci-color-text-primary);
}

.libci-project-switcher__row.is-archived .libci-project-switcher__name span,
.libci-project-switcher__row.is-archived .libci-project-switcher__path {
  color: var(--libci-color-text-tertiary);
}

.libci-project-switcher__path {
  font-size: var(--text-sm);
  color: var(--libci-color-text-tertiary);
}

.libci-project-switcher__actions {
  flex: 0 0 auto;
  display: flex;
  align-items: center;
  gap: var(--space-2);
}

.libci-project-switcher__drag-handle,
.libci-project-switcher__drag-handle.n-button {
  position: absolute;
  left: var(--space-xs);
  top: 50%;
  transform: translateY(-50%);
  display: flex;
  align-items: center;
  justify-content: center;
  width: 12px;
  height: 12px;
  padding: 0;
  border: none;
  background: transparent;
  color: var(--libci-color-text-tertiary);
  cursor: grab;
  border-radius: var(--radius-sm);
  user-select: none;
  opacity: 0;
  transition:
    color var(--transition-base) var(--ease-standard),
    background-color var(--transition-base) var(--ease-standard),
    opacity var(--transition-base) var(--ease-standard);
}

.libci-project-switcher__row:hover .libci-project-switcher__drag-handle,
.libci-project-switcher__row.is-active .libci-project-switcher__drag-handle {
  opacity: 1;
}

.libci-project-switcher__drag-handle:hover,
.libci-project-switcher__drag-handle.n-button:hover {
  color: var(--libci-color-primary);
  background: var(--libci-color-primary-soft);
}

.libci-project-switcher__drag-handle:active,
.libci-project-switcher__drag-handle.n-button:active {
  cursor: grabbing;
}

/* No hover on touch: the handle must stay visible, or the pinned area is silently draggable on mobile. */
@media (hover: none) {
  .libci-project-switcher__drag-handle,
  .libci-project-switcher__drag-handle.n-button {
    opacity: 1;
  }
}

.libci-project-switcher--ghost {
  opacity: 0.4;
}

.libci-project-switcher--chosen {
  cursor: grabbing;
  user-select: none;
}

.libci-project-switcher--drag {
  cursor: grabbing;
}

.libci-project-switcher__empty {
  padding: var(--space-section) var(--space-md);
  text-align: center;
  color: var(--libci-color-text-tertiary);
  font-size: var(--text-base);
}
</style>

<style scoped>
.libci-project-switcher-trigger {
  display: inline-flex;
  align-items: center;
  max-width: 280px;
  height: 32px;
  padding: 0 var(--space-10);
  border: none;
  background: transparent;
  border-radius: var(--radius-lg);
  cursor: pointer;
  color: var(--libci-color-nav-text);
  font-size: var(--text-md);
  transition: background-color var(--ease-standard);

  --n-avatar-size-override: 28px;
}

/* NButton wraps default slot content in __content: spacing must target that wrapper, not the slot children */
.libci-project-switcher-trigger :deep(.n-button__content) {
  align-items: center;
  display: flex;
  gap: var(--space-6);
}

.libci-project-switcher-trigger:hover {
  background: var(--libci-color-bg-subtle);
}

.libci-project-switcher-trigger__caret {
  flex: 0 0 auto;
  width: 14px;
  height: 14px;
  color: var(--libci-color-text-tertiary);
}
</style>
