<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { SelectOption, SelectRenderLabel } from "naive-ui";
import { NThing } from "naive-ui";
import type { ProjectLiteVO, ProjectVO } from "@/api/schema";
import { computed, h, ref } from "vue";
import { useI18n } from "vue-i18n";
import { ProjectsApi } from "@/api";
import { useRemoteCandidates } from "@/shared/composables/useRemoteCandidates";
import { renderAvatar } from "@/components/business/renderAvatar";
import SelectEmpty from "@/shared/components/ui/SelectEmpty.vue";

defineOptions({ name: "ProjectPinPopselect" });

const props = withDefaults(
  defineProps<{
    excludeIds?: number[];
    width?: number;
    placement?: "bottom" | "bottom-start" | "bottom-end" | "top" | "top-start" | "top-end";
  }>(),
  { width: 280, placement: "bottom-start", excludeIds: () => [] },
);

const emit = defineEmits<{
  (e: "pick", value: ProjectLiteVO): void;
}>();

const { t } = useI18n();

const {
  rows: searchRows,
  loading: searchLoading,
  onShow,
  onSearch,
} = useRemoteCandidates<ProjectVO>({
  run: q => ProjectsApi.search({ page: { size: 50, page: 1 }, body: { q } }).then(page => page.rows),
});

const excludeSet = computed(() => new Set(props.excludeIds ?? []));

interface ProjectOption extends SelectOption {
  project: ProjectVO;
}

const options = computed<ProjectOption[]>(() =>
  searchRows.value.filter(p => !excludeSet.value.has(p.id)).map(p => ({ label: p.fullPath, value: p.id, project: p })),
);

// Reset after picking, so reopening never keeps a stale highlight.
const value = ref<string | number | null>(null);

function onUpdate(v: string | number | Array<string | number> | null) {
  if (v == null) {
    return;
  }
  const id = Array.isArray(v) ? v[0] : v;
  const picked = searchRows.value.find(p => p.id === id);
  if (picked) {
    const vo: ProjectLiteVO = { id: picked.id, name: picked.name, fullPath: picked.fullPath };
    emit("pick", vo);
  }
  value.value = null;
}

// NThing builds its header from props.title / slots.header: the slot name must match or nothing renders.
const renderLabel: SelectRenderLabel = option => {
  const project = (option as ProjectOption).project;
  if (!project) {
    return option.label as string;
  }
  return h(
    NThing,
    {
      title: project.name,
      description: project.fullPath,
      descriptionClass: "libci-popselect-option__desc",
      style: { padding: "2px 0" },
    },
    {
      avatar: () =>
        renderAvatar({
          avatarRef: { kind: "project", id: project.id ?? 0, version: project.avatarRevision },
          name: project.name,
          size: 44,
          round: true,
        }),
    },
  );
};
</script>

<template>
  <NPopselect
    v-model:value="value"
    :filter="() => true"
    :options="options"
    :placeholder="t('feat.home.projects.pinned.searchPlaceholder')"
    :placement="placement"
    :render-label="renderLabel"
    :width="width"
    clearable
    filterable
    remote
    scrollable
    size="small"
    trigger="click"
    @search="onSearch"
    @update:show="onShow"
    @update:value="onUpdate"
  >
    <!-- `NPopselect` has no `loading` prop (it was a no-op attribute); the empty cell carries the state instead. -->
    <template #empty>
      <SelectEmpty :loading="searchLoading" />
    </template>
    <slot>
      <span>{{ t("feat.home.projects.pinned.add") }}</span>
    </slot>
  </NPopselect>
</template>
