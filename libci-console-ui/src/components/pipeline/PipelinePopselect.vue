<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { SelectOption } from "naive-ui";
import type { PipelineVO } from "@/api/schema";
import { computed, ref } from "vue";
import { useI18n } from "vue-i18n";
import { ProjectPipelinesApi } from "@/api";
import { useProjectScope } from "@/composables";
import { notifyError } from "@/shared/composables/useFeedback";

defineOptions({ name: "PipelinePopselect" });

const props = defineProps<{
  modelValue?: number | null;
}>();

const emit = defineEmits<{
  (e: "update:modelValue", value: number | null): void;
}>();

const { t } = useI18n();

const project = useProjectScope();
const projectId = computed(() => project.brief?.id ?? 0);

const pipelines = ref<PipelineVO[]>([]);
let hasLoaded = false;

async function loadOptions() {
  if (hasLoaded || !projectId.value) {
    return;
  }
  try {
    pipelines.value = await ProjectPipelinesApi.list({
      projectId: projectId.value,
      limit: 100,
      body: {},
    });
    hasLoaded = true;
  } catch (e) {
    notifyError(e);
  }
}

void loadOptions();

function onShow(shown: boolean) {
  if (shown) {
    void loadOptions();
  }
}

const selectedIid = computed(() => {
  if (props.modelValue == null) {
    return null;
  }
  return pipelines.value.find(p => p.id === props.modelValue)?.iid ?? null;
});

const triggerLabel = computed(() => (selectedIid.value != null ? `#${selectedIid.value}` : t("base.props.any.label")));

const options = computed<SelectOption[]>(() => [
  { label: t("base.props.any.label"), value: "__all__" },
  ...pipelines.value.map(p => ({
    label: `#${p.iid}`,
    value: p.id,
  })),
]);

function onUpdate(v: number | string | null) {
  if (v === "__all__" || v == null) {
    emit("update:modelValue", null);
    return;
  }
  emit("update:modelValue", Number(v));
}
</script>

<template>
  <!-- scrollable: up to hundreds of options, so the scroll container is required or the menu fills the viewport -->
  <NPopselect
    :options="options"
    :value="modelValue ?? '__all__'"
    scrollable
    size="small"
    trigger="click"
    @update:show="onShow"
    @update:value="onUpdate"
  >
    <slot :label="triggerLabel">
      <span>{{ triggerLabel }}</span>
    </slot>
  </NPopselect>
</template>
