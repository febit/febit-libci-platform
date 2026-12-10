<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { RunnerLiteVO } from "@/api/schema";
import { NDescriptionsItem, NPopover } from "naive-ui";
import { computed } from "vue";
import { useI18n } from "vue-i18n";
import IconLucideServer from "~icons/lucide/server";
import { ENUMS } from "@/components/meta/enums";

const props = withDefaults(
  defineProps<{
    runner?: RunnerLiteVO | null;
  }>(),
  { runner: null },
);
const { t } = useI18n();

const label = computed(() => props.runner?.name ?? "—");
const enabled = computed(() => props.runner?.enabled ?? false);
const locked = computed(() => props.runner?.locked ?? false);
const scope = computed(() => props.runner?.scope);
</script>

<template>
  <NPopover :delay="300" :duration="200" placement="right" style="max-width: var(--popover-max-width)" trigger="hover">
    <template #trigger>
      <slot name="trigger">
        <span class="libci-runner-display">
          <span
            :class="enabled ? 'is-enabled' : 'is-disabled'"
            :title="enabled ? t('entity.runner.status.enabled.label') : t('entity.runner.props.disabled.label')"
            class="libci-runner-display__dot"
          />
          <span class="libci-runner-display__name libci-truncate">{{ label }}</span>
          <ColorTag v-if="scope" :label="scope" bordered class="libci-runner-display__scope" size="tiny" />
          <ColorTag
            v-if="locked"
            :color="ENUMS.locked.T.color"
            :label="t('entity.runner.props.locked.label')"
            bordered
            class="libci-runner-display__lock"
            size="tiny"
          />
        </span>
      </slot>
    </template>
    <div class="libci-runner-display-popover">
      <div class="libci-pop-header">
        <IconLucideServer :size="14" />
        <span class="libci-runner-display-popover__title libci-truncate">{{ label }}</span>
      </div>
      <DescGroup :columns="1">
        <NDescriptionsItem :label="t('entity.runner.props.id.label')">
          <CopyableText v-if="props.runner?.id != null" :value="String(props.runner.id)" mono />
          <span v-else>—</span>
        </NDescriptionsItem>
        <NDescriptionsItem :label="t('entity.runner.props.name.label')">
          {{ label }}
        </NDescriptionsItem>
        <NDescriptionsItem :label="t('entity.runner.props.status.label')">
          {{ enabled ? t("entity.runner.status.enabled.label") : t("entity.runner.props.disabled.label") }}
        </NDescriptionsItem>
        <NDescriptionsItem v-if="scope" :label="t('entity.runner.props.scope.label')">
          {{ scope }}
        </NDescriptionsItem>
        <NDescriptionsItem v-if="locked" :label="t('entity.runner.props.locked.label')"> ✓</NDescriptionsItem>
      </DescGroup>
    </div>
  </NPopover>
</template>

<style scoped>
.libci-runner-display {
  align-items: flex-start;
  display: inline-flex;
  gap: var(--space-sm);
  line-height: 20px;
  max-width: 100%;
  vertical-align: top;
}

.libci-runner-display__dot {
  flex-shrink: 0;
  width: 9px;
  height: 9px;
  border-radius: 50%;
  transition: background-color var(--transition-base) var(--ease-standard);
}

.libci-runner-display__dot.is-enabled {
  background: var(--libci-color-success);
  box-shadow: 0 0 0 3px color-mix(in srgb, var(--libci-color-success) 22%, transparent);
}

.libci-runner-display__dot.is-disabled {
  background: var(--libci-color-text-tertiary);
}

.libci-runner-display__scope {
  flex-shrink: 0;
}

.libci-runner-display__lock {
  flex-shrink: 0;
}
</style>

<!-- NPopover content teleports to body, so scoped styles do not apply. -->
<style>
.libci-runner-display-popover {
  min-width: 220px;
}

.libci-runner-display-popover__title {
  font-size: var(--text-md);
  font-weight: 600;
}
</style>
