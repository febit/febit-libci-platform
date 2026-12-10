<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { SelectOption } from "naive-ui";
import { NSelect } from "naive-ui";
import type { GitRepoLiteVO } from "@/api/schema";
import { computed } from "vue";
import { useI18n } from "vue-i18n";
import { ProjectGitReposApi } from "@/api";
import { useProjectScopedFetch } from "@/composables";
import SelectEmpty from "@/shared/components/ui/SelectEmpty.vue";
import { renderRepoLabel } from "./gitRepoOption";

const props = withDefaults(
  defineProps<{
    modelValue?: string | null;
    placeholder?: string;
    disabled?: boolean;
    clearable?: boolean;
    name?: string;
    size?: "small" | "medium" | "large";
  }>(),
  {
    modelValue: null,
    disabled: false,
    clearable: true,
    name: undefined,
    size: "medium",
  },
);

const emit = defineEmits<{ (e: "update:modelValue", v: string | null): void }>();

const { t } = useI18n();

const resolvedPlaceholder = computed(() => props.placeholder || t("cmp.gitRepoSelect.placeholder"));

const fetch = useProjectScopedFetch<GitRepoLiteVO[]>(projectId => ProjectGitReposApi.list({ projectId }));

const repos = computed<GitRepoLiteVO[]>(() => fetch.lastData.value ?? []);

const loading = computed(() => fetch.state.value.kind === "loading");

const options = computed<SelectOption[]>(() =>
  repos.value.map<SelectOption>(r => ({
    label: r.instance?.name ? `${r.name ?? r.path}  (${r.instance.name})` : (r.name ?? r.path),
    value: String(r.id),
  })),
);

const renderLabel = (option: SelectOption) => renderRepoLabel(repos.value, option);

function onUpdate(v: string | null) {
  emit("update:modelValue", v);
}
</script>

<template>
  <span class="libci-repo-select">
    <NSelect
      :clearable="clearable"
      :disabled="disabled"
      :options="options"
      :placeholder="resolvedPlaceholder"
      :render-label="renderLabel"
      :size="size"
      :value="modelValue"
      filterable
      @update:value="onUpdate"
    >
      <template #empty>
        <SelectEmpty :loading="loading" />
      </template>
    </NSelect>
  </span>
</template>

<style scoped>
.libci-repo-select {
  display: inline-flex;
  width: 100%;
}
</style>
