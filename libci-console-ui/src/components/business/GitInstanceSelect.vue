<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { SelectOption } from "naive-ui";
import { NSelect, NTag } from "naive-ui";
import type { GitInstanceLiteVO } from "@/api/schema";
import type { Source } from "@/shared/source";
import { computed, h, ref } from "vue";
import { useI18n } from "vue-i18n";
import { GitInstancesApi } from "@/api";
import SelectEmpty from "@/shared/components/ui/SelectEmpty.vue";
import { useFetch } from "@/shared/composables/useFetch";
import { renderBrandIcon } from "@/components/git/gitRepoOption";
import { gitInstanceKindMeta } from "@/components/meta/enums";

const props = withDefaults(
  defineProps<{
    modelValue?: string | null;
    placeholder?: string;
    disabled?: boolean;
    clearable?: boolean;
    name?: string;
    quickLinkOnly?: boolean;
  }>(),
  {
    modelValue: null,
    disabled: false,
    clearable: true,
    name: undefined,
    quickLinkOnly: false,
  },
);

const emit = defineEmits<{ (e: "update:modelValue", v: string | null): void }>();
const { t } = useI18n();

function instanceSource(_ctx: { signal?: AbortSignal }): Source<GitInstanceLiteVO[]> {
  return GitInstancesApi.list({});
}

// No errorsToCaller: a dropdown has no inline error spot, so errors go to notify.
const fetch = useFetch<GitInstanceLiteVO[]>(instanceSource, { immediate: true });

const instances = computed<GitInstanceLiteVO[]>(() => fetch.lastData.value ?? []);

const loading = computed(() => fetch.state.value.kind === "loading");

const query = ref("");

const filteredOptions = computed<SelectOption[]>(() => {
  const q = query.value.trim().toLowerCase();
  return instances.value
    .filter(it => {
      if (props.quickLinkOnly && it.quickLinkEnabled !== true) {
        return false;
      }
      if (!q) {
        return true;
      }
      return (it.name?.toLowerCase().includes(q) ?? false) || (it.slug?.toLowerCase().includes(q) ?? false);
    })
    .map<SelectOption>(it => ({
      label: it.name,
      value: it.id == null ? undefined : String(it.id),
      disabled: !it.enabled,
    }));
});

function renderLabel(option: SelectOption & { disabled?: boolean }) {
  const inst = instances.value.find(it => it.id != null && String(it.id) === option.value);
  if (!inst) {
    return option.label as string;
  }

  const kind = inst.kind;
  const item = gitInstanceKindMeta(kind);

  return h("div", { class: "libci-gis-option" }, [
    renderBrandIcon(kind, 16, { marginRight: "6px" }),
    h("span", { class: "libci-gis-option__name libci-truncate" }, inst.name),
    !inst.enabled
      ? h(NTag, { type: "warning", size: "small", bordered: false }, { default: () => t("base.status.disabled") })
      : null,
    h("span", { class: "libci-gis-option__kind" }, item.label),
  ]);
}

function onSearch(value: string) {
  query.value = value;
}

function onUpdate(v: string | null) {
  emit("update:modelValue", v);
}
</script>

<template>
  <span class="libci-gis-root">
    <NSelect
      :clearable="clearable"
      :disabled="disabled"
      :options="filteredOptions"
      :placeholder="placeholder || t('cmp.selects.gitInstancePlaceholder')"
      :render-label="renderLabel"
      :value="modelValue"
      filterable
      @search="onSearch"
      @update:value="onUpdate"
    >
      <template #empty>
        <SelectEmpty :loading="loading" />
      </template>
    </NSelect>
  </span>
</template>

<style scoped>
.libci-gis-root {
  display: inline-flex;
  flex-direction: column;
  width: 100%;
}
</style>

<style>
.libci-gis-option {
  display: flex;
  align-items: center;
  gap: var(--space-6);
  width: 100%;
}

.libci-gis-option__name {
  flex: 1;
}

.libci-gis-option__kind {
  font-size: var(--text-xs);
  color: var(--libci-color-text-tertiary);
  flex-shrink: 0;
}
</style>
