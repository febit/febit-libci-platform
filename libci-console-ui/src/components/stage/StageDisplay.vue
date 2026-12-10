<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import { NDescriptionsItem, NPopover } from "naive-ui";
import { computed } from "vue";
import { useI18n } from "vue-i18n";
import IconLucideMilestone from "~icons/lucide/milestone";

const props = withDefaults(
  defineProps<{
    stage?: string | null;
    stageIid?: number | null;
    showIid?: boolean;
  }>(),
  { stage: null, stageIid: null, showIid: false },
);
const { t } = useI18n();

const label = computed(() => props.stage ?? "—");
</script>

<template>
  <NPopover
    :delay="300"
    :disabled="!stage && stageIid == null"
    :duration="200"
    placement="right"
    style="max-width: var(--popover-max-width)"
    trigger="hover"
  >
    <template #trigger>
      <slot name="trigger">
        <span class="libci-stage-display">
          <IconLucideMilestone :size="14" />
          <span v-if="showIid && stageIid != null" class="libci-stage-display__iid">{{ stageIid }}.</span>
          <span class="libci-stage-display__name libci-truncate">{{ label }}</span>
        </span>
      </slot>
    </template>

    <div class="libci-stage-display-popover">
      <div class="libci-pop-header">
        <IconLucideMilestone :size="16" />
        <span class="libci-stage-display-popover__title libci-truncate">{{ label }}</span>
      </div>
      <DescGroup :columns="1">
        <NDescriptionsItem :label="t('cmp.stageDisplay.props.name.label')">
          <CopyableText :value="label" mono />
        </NDescriptionsItem>
        <NDescriptionsItem v-if="stageIid != null" :label="t('cmp.stageDisplay.props.iid.label')">
          {{ stageIid }}
        </NDescriptionsItem>
      </DescGroup>
    </div>
  </NPopover>
</template>

<style scoped>
.libci-stage-display {
  align-items: flex-start;
  cursor: default;
  display: inline-flex;
  gap: var(--space-xs);
  line-height: 20px;
  max-width: 100%;
  vertical-align: top;
}

.libci-stage-display__iid {
  color: var(--libci-color-text-tertiary);
}

.libci-stage-display__name {
  min-width: 0;
}
</style>

<!-- NPopover content teleports to body, so scoped styles do not apply. -->
<style>
.libci-stage-display-popover {
  min-width: 240px;
}

.libci-stage-display-popover__title {
  font-size: var(--text-md);
  font-weight: 600;
}
</style>
