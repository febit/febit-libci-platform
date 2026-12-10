<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script generic="TLevel extends string" lang="ts" setup>
import type { Component } from "vue";

defineOptions({ name: "GitRepoScopeSwitcher" });

const props = defineProps<{
  options: Array<{ value: TLevel; label: string; icon?: Component }>;
  repoLevel: TLevel;
  repoPlaceholder?: string;
}>();

const level = defineModel<TLevel>({ required: true });
const repoId = defineModel<string | null>("repoId", { required: true });

const { t } = useI18n();

const placeholder = computed(() => props.repoPlaceholder ?? t("base.props.gitRepo"));

function onLevel(value: string): void {
  level.value = value as TLevel;
}
</script>

<template>
  <SegmentedSwitcher :composite="repoLevel" :model-value="level" :options="options" @update:model-value="onLevel">
    <template #composite>
      <GitRepoPopselect v-model="repoId">
        <template #default="{ label, brandIcon, brandIconColor }">
          <NButton
            :aria-selected="level === repoLevel"
            :class="{ 'is-active': level === repoLevel }"
            class="libci-segmented__item"
            quaternary
            role="tab"
            @click="onLevel(repoLevel)"
          >
            <component
              :is="brandIcon"
              v-if="brandIcon"
              :color="brandIconColor"
              :height="18"
              :width="18"
              class="libci-segmented__repo-icon"
            />
            <span v-if="label" class="libci-segmented__item-label">{{ label }}</span>
            <span v-else>{{ placeholder }}</span>
            <IconLucideChevronDown :size="16" />
          </NButton>
        </template>
      </GitRepoPopselect>
    </template>
  </SegmentedSwitcher>
</template>

<style scoped>
.libci-segmented__repo-icon {
  flex-shrink: 0;
}
</style>
