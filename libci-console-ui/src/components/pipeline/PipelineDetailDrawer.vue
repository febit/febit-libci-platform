<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import { useI18n } from "vue-i18n";
import PipelineDetailView from "./PipelineDetailView.vue";

const props = defineProps<{
  pipelineId: number | null;
  readonly?: boolean;
}>();
const show = defineModel<boolean>("show", { required: true });

const { t } = useI18n();

function closeAction(): Promise<void> {
  show.value = false;
  return Promise.resolve();
}
</script>

<template>
  <NDrawer v-model:show="show" :width="960" placement="right">
    <template #header>
      <span>{{ t("entity.pipelinePlan.props.name.label") }}</span>
    </template>

    <div class="libci-pipeline-detail-drawer__body">
      <PipelineDetailView :back-action="closeAction" :pipeline-id="props.pipelineId" :readonly="props.readonly" />
    </div>
  </NDrawer>
</template>

<style scoped>
/* NDrawer teleports only the shell: the default slot keeps this scope id, so no global block is needed. */
.libci-pipeline-detail-drawer__body {
  display: flex;
  flex-direction: column;
  height: 100%;
}
</style>
