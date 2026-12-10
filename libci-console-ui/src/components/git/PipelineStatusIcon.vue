<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { PipelineStatus } from "@/api/schema";
import { computed } from "vue";
import { ENUMS, PIPELINE_STATUS_ICON, pipelineStatusMeta } from "@/components/meta/enums";

const props = withDefaults(defineProps<{ status?: PipelineStatus; size?: number }>(), { size: 15 });

const { t } = useI18n();

const meta = computed(() => (props.status ? pipelineStatusMeta(props.status) : null));

/** Falls back to the `created` dot when there is no pipeline yet. */
const icon = computed(() => meta.value?.icon ?? PIPELINE_STATUS_ICON.created);
const color = computed(() => {
  const current = props.status;
  return (current ? ENUMS.pipelineStatus[current]?.color : undefined) ?? "var(--libci-color-text-tertiary)";
});
const tooltip = computed(() =>
  props.status ? (ENUMS.pipelineStatus[props.status]?.label?.() ?? props.status) : t("cmp.pipelineStatus.noPipeline"),
);
</script>

<template>
  <span
    :class="{ 'libci-pipeline-status--none': !meta }"
    :style="{ color }"
    :title="tooltip"
    class="libci-pipeline-status"
  >
    <component :is="icon" :class="{ 'libci-status-spin': meta?.spin }" :size="size" />
  </span>
</template>

<style scoped>
.libci-pipeline-status {
  display: inline-flex;
  flex-shrink: 0;
  align-items: center;
  justify-content: center;
}

.libci-pipeline-status--none {
  opacity: 0.5;
}
</style>
