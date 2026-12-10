<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { ProjectLiteVO } from "@/api/schema";
import { NDescriptionsItem, NPopover } from "naive-ui";
import { computed } from "vue";
import { useI18n } from "vue-i18n";
import { ENUMS } from "@/components/meta/enums";

const props = withDefaults(
  defineProps<{
    project: ProjectLiteVO | null | undefined;
    fallbackId?: number | null;
  }>(),
  { fallbackId: null },
);

const { t } = useI18n();

const label = computed(
  () =>
    props.project?.name?.trim()
    || props.project?.fullPath?.trim()
    || (props.fallbackId != null ? `#${props.fallbackId}` : "—"),
);
const fullPath = computed(() => props.project?.fullPath?.trim() ?? "");
const showPath = computed(() => Boolean(fullPath.value) && fullPath.value !== label.value);
const id = computed(() => props.project?.id ?? props.fallbackId);
</script>

<template>
  <NPopover :delay="300" :duration="200" placement="right" style="max-width: var(--popover-max-width)" trigger="hover">
    <template #trigger>
      <span class="libci-project-display">
        <span class="libci-project-display__name libci-truncate">{{ label }}</span>
        <span v-if="showPath" class="libci-project-display__path libci-truncate">{{ fullPath }}</span>
      </span>
    </template>

    <div class="libci-project-display-popover">
      <div class="libci-pop-header">
        <span class="libci-project-display-popover__title libci-truncate">{{ label }}</span>
      </div>
      <DescGroup :columns="1">
        <NDescriptionsItem :label="t('base.props.id')">
          <CopyableText v-if="id != null" :value="String(id)" mono />
          <span v-else>—</span>
        </NDescriptionsItem>
        <NDescriptionsItem :label="t('base.props.name')">
          {{ props.project?.name ?? "—" }}
        </NDescriptionsItem>
        <NDescriptionsItem :label="t('base.props.fullPath')">
          <CopyableText v-if="fullPath" :value="fullPath" mono />
          <span v-else>—</span>
        </NDescriptionsItem>
        <NDescriptionsItem v-if="props.project" :label="t('base.props.archived')">
          <EnumDisplay :options="ENUMS.archived" :value="props.project.archived ?? false" size="small" />
        </NDescriptionsItem>
      </DescGroup>
    </div>
  </NPopover>
</template>

<style scoped>
.libci-project-display {
  align-items: flex-start;
  cursor: default;
  display: inline-flex;
  flex-direction: column;
  gap: 2px;
  line-height: 20px;
  max-width: 100%;
  min-width: 0;
  vertical-align: top;
}

.libci-project-display__name {
  color: var(--libci-color-text-primary);
}

.libci-project-display__path {
  color: var(--libci-color-text-tertiary);
  font-size: var(--text-sm);
}
</style>

<!-- NPopover content teleports to body, so scoped styles do not apply. -->
<style>
.libci-project-display-popover {
  min-width: 240px;
}

.libci-project-display-popover__title {
  font-size: var(--text-md);
  font-weight: 600;
}
</style>
