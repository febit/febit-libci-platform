<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { SelectOption, SelectRenderLabel } from "naive-ui";
import type { Component } from "vue";
import { computed } from "vue";
import type { GitRepoLiteVO } from "@/api/schema";
import { useI18n } from "vue-i18n";
import { ProjectGitReposApi } from "@/api";
import { useProjectScope } from "@/composables";
import { useFetch } from "@/shared/composables/useFetch";
import { gitInstanceKindMeta } from "@/components/meta/enums";
import { renderRepoLabel } from "./gitRepoOption";

defineOptions({ name: "GitRepoPopselect" });

const props = withDefaults(
  defineProps<{
    modelValue?: string | string[] | null;
    multiple?: boolean;
    width?: number | "trigger";
    placement?: "bottom" | "bottom-start" | "bottom-end" | "top" | "top-start" | "top-end";
  }>(),
  { width: 320, placement: "bottom-start" },
);

const emit = defineEmits<{
  (e: "update:modelValue", value: string | string[] | null): void;
}>();

const { t } = useI18n();

const project = useProjectScope();
const projectId = computed(() => project.brief?.id ?? 0);

let hasLoaded = false;
const reposFetch = useFetch<GitRepoLiteVO[]>(() => ProjectGitReposApi.list({ projectId: projectId.value }), {
  immediate: false,
  onSuccess: () => {
    hasLoaded = true;
  },
});
const repos = computed(() => reposFetch.lastData.value ?? []);

function loadOptions() {
  if (hasLoaded || !projectId.value) {
    return;
  }
  void reposFetch.run();
}

void loadOptions();

function onShow(shown: boolean) {
  if (shown) {
    void loadOptions();
  }
}

const repoOptions = computed<SelectOption[]>(() => repos.value.map(r => ({ label: r.name ?? r.path, value: r.id })));

const selectedRepos = computed<GitRepoLiteVO[]>(() => {
  if (props.multiple) {
    const ids = new Set((props.modelValue as string[]) ?? []);
    return repos.value.filter(r => ids.has(String(r.id)));
  }
  const single = repos.value.find(r => String(r.id) === (props.modelValue as string));
  return single ? [single] : [];
});

const triggerLabel = computed(() => {
  if (props.multiple) {
    const n = selectedRepos.value.length;
    return n === 0 ? null : t("cmp.gitRepoPopselect.selectedCount", { n });
  }
  return selectedRepos.value[0]?.name ?? null;
});

const label = computed(() => triggerLabel.value ?? t("cmp.gitRepoPopselect.any"));

const brand = computed<{ icon: Component; color: string | undefined } | undefined>(() => {
  const repo = selectedRepos.value[0];
  if (!repo) {
    return undefined;
  }
  const item = gitInstanceKindMeta(repo.instance?.kind);
  return {
    icon: item.icon,
    color: item.iconColor,
  };
});

const renderLabel: SelectRenderLabel = option => renderRepoLabel(repos.value, option);

function onUpdate(value: string | number | Array<string | number> | null) {
  if (value == null) {
    emit("update:modelValue", props.multiple ? [] : null);
    return;
  }
  if (Array.isArray(value)) {
    emit("update:modelValue", value.map(String));
  } else {
    emit("update:modelValue", String(value));
  }
}
</script>

<template>
  <NPopselect
    :multiple="multiple"
    :options="repoOptions"
    :placement="placement"
    :render-label="renderLabel"
    :value="modelValue"
    :width="width"
    scrollable
    size="small"
    trigger="click"
    @update:show="onShow"
    @update:value="onUpdate"
  >
    <slot :brand-icon="brand?.icon" :brand-icon-color="brand?.color" :label="label">
      <span>{{ label }}</span>
    </slot>
  </NPopselect>
</template>
