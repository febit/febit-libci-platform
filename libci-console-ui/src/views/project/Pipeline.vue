<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import { computed, watch } from "vue";
import { useRoute, useRouter } from "vue-router";
import { usePageTitle } from "@/shared/composables/usePageTitle";
import { projectSectionPath } from "@/router/projectRoutes";
import { useProjectStore } from "@/stores/project";
import { numericId } from "@/shared/http/dsl";

const route = useRoute();
const router = useRouter();
const projectStore = useProjectStore();
const { t } = useI18n();

// An illegal id resolves to null: never send a request bound to fail.
const pipelineId = computed(() => {
  const id = numericId(route.params.pipelineId);
  return id > 0 ? id : null;
});

watch(
  pipelineId,
  id => {
    if (id == null) {
      void backToList();
    }
  },
  { immediate: true },
);

usePageTitle(() => (pipelineId.value == null ? null : t("feat.projectPipeline.title", { iid: pipelineId.value })));

async function backToList(): Promise<void> {
  const fullPath = projectStore.fullPath;
  if (!fullPath) {
    // Never navigate to `/projects//-/pipelines` before the brief resolves.
    return;
  }
  await router.push(projectSectionPath(fullPath, "pipelines"));
}
</script>

<template>
  <section class="libci-page">
    <PageHeader :title="t('entity.pipelinePlan.props.name.label')" />
    <div class="libci-panel libci-pipeline-detail">
      <PipelineDetailView
        v-if="pipelineId != null"
        :back-action="() => backToList()"
        :pipeline-id="pipelineId"
        :readonly="projectStore.brief?.archived"
      />
    </div>
  </section>
</template>

<style scoped>
/* Padding must be 0: .libci-panel's default padding pushes the slide panel / overlay off the right edge. */
.libci-pipeline-detail {
  padding: 0;
}
</style>
