<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { SelectOption } from "naive-ui";
import { NSelect } from "naive-ui";
import type { CiVarNamespaceBriefVO } from "@/api/schema";
import { computed, h } from "vue";
import { useI18n } from "vue-i18n";
import { ProjectCiVarNamespacesApi } from "@/api";
import SelectEmpty from "@/shared/components/ui/SelectEmpty.vue";

import { useProjectScopedFetch } from "@/composables";
import { readyData } from "@/shared/composables/useFetch";
import { ENUMS } from "@/components/meta/enums";

const props = withDefaults(
  defineProps<{
    modelValue?: string | null;
    placeholder?: string;
    disabled?: boolean;
    clearable?: boolean;
    name?: string;
    leadingOption?: string;
    /**
     * Kept empty in submit forms (empty = backend default namespace), while filters must pass a concrete value
     * (`UNIVERSAL_VAR_NAMESPACE` in `api/schema`).
     */
    leadingOptionValue?: string;
  }>(),
  {
    modelValue: null,
    disabled: false,
    clearable: true,
    name: undefined,
    leadingOption: undefined,
    leadingOptionValue: "",
  },
);

const emit = defineEmits<{ (e: "update:modelValue", v: string | null): void }>();
const { t } = useI18n();

// No errorsToCaller: a popup has no inline error spot, so errors go to notify or the options silently go empty.
const fetch = useProjectScopedFetch<CiVarNamespaceBriefVO[]>(projectId =>
  ProjectCiVarNamespacesApi.list({ projectId, body: { projectId } }),
);

const namespaces = computed<CiVarNamespaceBriefVO[]>(() => readyData(fetch.state.value) ?? []);

const loading = computed(() => fetch.state.value.kind === "loading");

const options = computed<SelectOption[]>(() => {
  const list = namespaces.value.map<SelectOption>(e => ({
    label: e.name,
    value: e.name,
    tier: e.tier,
  }));
  if (props.leadingOption) {
    list.unshift({
      label: props.leadingOption,
      value: props.leadingOptionValue,
      plain: true,
    } as NamespaceOption);
  }
  return list;
});

type NamespaceOption = SelectOption & { tier?: string; plain?: boolean };

function renderLabel(option: NamespaceOption) {
  // The leading item's value can be a real value like "-", so it is marked by `plain`, not by truthiness.
  if (option.plain || !option.value || option.label === t("base.action.all.label")) {
    return h("span", {}, option.label as string);
  }
  const tier = (option.tier as string) ?? "other";
  return h("div", { class: "libci-namespace-node" }, [
    h("span", { class: "libci-namespace-node__label" }, option.label as string),
    h(EnumDisplay, { options: ENUMS.tier, value: tier, size: "tiny" }),
  ]);
}

function onUpdate(v: string | null) {
  emit("update:modelValue", v);
}
</script>

<template>
  <span class="libci-namespace-select">
    <NSelect
      :clearable="clearable"
      :disabled="disabled"
      :options="options"
      :placeholder="placeholder || t('cmp.selects.namespacePlaceholder')"
      :render-label="renderLabel"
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
.libci-namespace-select {
  display: inline-flex;
  width: 100%;
}
</style>
