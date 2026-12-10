<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { SortableEvent } from "sortablejs";
import type { ProjectLiteVO } from "@/api/schema";
import { useSortable } from "@vueuse/integrations/useSortable";
import { storeToRefs } from "pinia";
import { computed, ref } from "vue";
import { useI18n } from "vue-i18n";
import { useRouter } from "vue-router";
import IconLucideGripVertical from "~icons/lucide/grip-vertical";
import IconLucidePin from "~icons/lucide/pin";

import { useProjectStar } from "@/composables";
import { projectHomePath } from "@/router/projectRoutes";
import { useGridColumnCount } from "@/shared/composables/useGridColumnCount";
import { useAuthStore } from "@/stores/auth";
import { PIN_LIMIT, usePinsStore } from "@/stores/pins";
import CtaCard from "@/components/ui/CtaCard.vue";

const { t } = useI18n();
const router = useRouter();
const authStore = useAuthStore();

const pins = usePinsStore();
const { rows: pinnedRows, loading: pinsLoading, loadError: pinsError } = storeToRefs(pins);
const { ensureLoaded, togglePin, reorder, reload: reloadPins } = pins;
const { toggle: toggleStar } = useProjectStar();

void ensureLoaded();

function openProject(p: { fullPath?: string | null }) {
  if (p.fullPath) {
    void router.push(projectHomePath(p.fullPath));
  }
}

const excludeIds = computed(() => pinnedRows.value.map(r => r.id).filter((id): id is number => id != null));

function onPickProject(vo: ProjectLiteVO) {
  void togglePin(vo);
}

const gridEl = ref<HTMLElement | null>(null);
const colCount = useGridColumnCount(gridEl, 260);

const pinWide = computed(() => pinnedRows.value.length === 0 || pinnedRows.value.length % colCount.value === 0);

// onUpdate must stay a noop: the move is applied once in onEnd, a second application would double it.
useSortable(gridEl, pinnedRows, {
  handle: ".libci-pin-drag-handle",
  draggable: ".libci-pin-item",
  // The grid is not rendered on first paint: wait for the element to appear.
  watchElement: true,
  onUpdate: () => {},
  animation: 160,
  ghostClass: "libci-pin-ghost",
  chosenClass: "libci-pin-chosen",
  dragClass: "libci-pin-drag",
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
  <section>
    <WidgetState v-if="pinsLoading && pinnedRows.length === 0" kind="loading" />
    <WidgetState v-else-if="pinsError && pinnedRows.length === 0" :error="pinsError" :retry="reloadPins" kind="error" />
    <template v-else>
      <div ref="gridEl" class="libci-project-grid">
        <div v-for="p in pinnedRows" :key="p.id" class="libci-pin-item">
          <NButton
            :aria-label="t('feat.home.projects.dragHandle.label')"
            :title="t('feat.home.projects.dragHandle.label')"
            class="libci-pin-drag-handle"
            quaternary
          >
            <IconLucideGripVertical />
          </NButton>
          <ProjectCard
            :elevated="true"
            :pinned="true"
            :project="p"
            @open="openProject"
            @pin="togglePin"
            @star="toggleStar"
          />
        </div>
        <div
          v-if="authStore.isLoggedIn && pinnedRows.length < PIN_LIMIT"
          :class="{ 'libci-pin-cta--wide': pinWide }"
          class="libci-pin-cta"
        >
          <ProjectPinPopselect :exclude-ids="excludeIds" @pick="onPickProject">
            <CtaCard :label="t('base.action.add.label')" :wide="pinWide">
              <template #icon>
                <IconLucidePin />
              </template>
            </CtaCard>
          </ProjectPinPopselect>
        </div>
      </div>
    </template>
  </section>
</template>

<style scoped>
/* The wrapped card must fill the grid cell without overflowing its width. */
.libci-pin-item > .libci-project-card {
  flex: 1 1 auto;
  min-width: 0;
}
</style>
