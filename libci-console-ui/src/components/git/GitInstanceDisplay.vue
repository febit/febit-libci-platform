<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { GitInstanceLiteVO } from "@/api/schema";
import type { Component } from "vue";
import { computed } from "vue";
import { NDescriptionsItem, NPopover } from "naive-ui";
import { useI18n } from "vue-i18n";
import { gitInstanceKindMeta } from "@/components/meta/enums";

const props = withDefaults(
  defineProps<{
    instance: GitInstanceLiteVO | null | undefined;
    fallbackId?: number | null;
  }>(),
  { fallbackId: null },
);

const { t } = useI18n();
const meta = computed(() => gitInstanceKindMeta(props.instance?.kind));
const icon = computed(() => meta.value.icon as Component);
const label = computed(() => {
  const instance = props.instance;
  if (!instance) {
    return props.fallbackId != null ? `#${props.fallbackId}` : "—";
  }
  return instance.slug ? `${instance.name ?? instance.slug} (${instance.slug})` : (instance.name ?? "—");
});
const id = computed(() => props.instance?.id ?? props.fallbackId);
</script>

<template>
  <NPopover :delay="300" :duration="200" placement="right" style="max-width: var(--popover-max-width)" trigger="hover">
    <template #trigger>
      <span class="libci-git-instance-display">
        <component :is="icon" :color="meta.iconColor" :height="16" :width="16" style="flex-shrink: 0" />
        <span class="libci-truncate">{{ label }}</span>
      </span>
    </template>
    <div class="libci-git-instance-display-popover">
      <div class="libci-pop-header">
        <component :is="icon" :color="meta.iconColor" :height="14" :width="14" style="flex-shrink: 0" />
        <span class="libci-git-instance-display-popover__title libci-truncate">{{
          props.instance?.name ?? (props.fallbackId != null ? `#${props.fallbackId}` : "—")
        }}</span>
      </div>
      <DescGroup :columns="1">
        <NDescriptionsItem :label="t('base.props.id')">
          <CopyableText v-if="id != null" :value="String(id)" mono />
          <span v-else>—</span>
        </NDescriptionsItem>
        <NDescriptionsItem :label="t('base.props.name')">
          {{ props.instance?.name ?? "—" }}
        </NDescriptionsItem>
        <NDescriptionsItem :label="t('base.props.slug')">
          {{ props.instance?.slug ?? "—" }}
        </NDescriptionsItem>
      </DescGroup>
    </div>
  </NPopover>
</template>

<style scoped>
.libci-git-instance-display {
  align-items: flex-start;
  cursor: default;
  display: inline-flex;
  gap: var(--space-xs);
  line-height: 20px;
  max-width: 100%;
  min-width: 0;
  vertical-align: top;
}
</style>

<!-- NPopover content teleports to body, so scoped styles do not apply. -->
<style>
.libci-git-instance-display-popover {
  min-width: 220px;
}

.libci-git-instance-display-popover__title {
  font-size: var(--text-md);
  font-weight: 600;
}
</style>
