<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { SelectOption, SelectRenderLabel } from "naive-ui";
import { NThing } from "naive-ui";
import type { GitRepoCardData, GitRepoLiteVO } from "@/api/schema";
import { computed, h, ref } from "vue";
import { useI18n } from "vue-i18n";
import { ProjectGitReposApi } from "@/api";
import { useProjectScope } from "@/composables";
import { useRemoteCandidates } from "@/shared/composables/useRemoteCandidates";
import { gitInstanceKindMeta } from "@/components/meta/enums";
import { projectNotLoadedError } from "@/shared/http/error";
import { requireValue } from "@/shared/utils/require";
import SelectEmpty from "@/shared/components/ui/SelectEmpty.vue";

defineOptions({ name: "GitRepoPinPopselect" });

const props = withDefaults(
  defineProps<{
    excludeIds?: number[];
    width?: number;
    placement?: "bottom" | "bottom-start" | "bottom-end" | "top" | "top-start" | "top-end";
  }>(),
  { width: 280, placement: "bottom-start", excludeIds: () => [] },
);

const emit = defineEmits<{
  (e: "pick", value: GitRepoCardData): void;
}>();

const { t } = useI18n();
const project = useProjectScope();

const {
  rows: searchRows,
  loading: searchLoading,
  onShow,
  onSearch,
} = useRemoteCandidates<GitRepoLiteVO>({
  run: q =>
    ProjectGitReposApi.list({
      projectId: requireValue(project.brief?.id, projectNotLoadedError()),
      body: { q },
    }),
});

const excludeSet = computed(() => new Set(props.excludeIds ?? []));

interface RepoOption extends SelectOption {
  repo: GitRepoLiteVO;
}

const options = computed<RepoOption[]>(() =>
  searchRows.value
    .filter(r => r.id != null && !excludeSet.value.has(r.id))
    .map(r => ({ label: r.path, value: r.id, repo: r })),
);

const value = ref<string | number | null>(null);

function onUpdate(v: string | number | Array<string | number> | null) {
  if (v == null) {
    return;
  }
  const id = Array.isArray(v) ? v[0] : v;
  const picked = searchRows.value.find(r => r.id === id);
  if (picked) {
    emit("pick", { ...picked });
  }
  value.value = null;
}

const renderLabel: SelectRenderLabel = option => {
  const repo = (option as RepoOption).repo;
  if (!repo) {
    return option.label as string;
  }
  const brand = gitInstanceKindMeta(repo.instance?.kind);
  return h(
    NThing,
    {
      title: repo.name ?? repo.path,
      description: repo.path,
      descriptionClass: "libci-popselect-option__desc",
      style: { padding: "2px 0" },
    },
    {
      avatar: () =>
        h("span", { style: { color: brand.iconColor, display: "inline-flex" } }, [h(brand.icon, { size: 24 })]),
    },
  );
};
</script>

<template>
  <NPopselect
    v-model:value="value"
    :filter="() => true"
    :options="options"
    :placeholder="t('feat.projectGitRepos.pinned.searchPlaceholder')"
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
      <span>{{ t("feat.projectGitRepos.pinned.add") }}</span>
    </slot>
  </NPopselect>
</template>
