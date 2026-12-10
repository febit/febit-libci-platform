<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import { NDescriptions } from "naive-ui";
import { computed, useAttrs, useSlots } from "vue";

const props = defineProps<{
  title?: string;
}>();

const attrs = useAttrs();
const slots = useSlots();
const showTitle = computed(() => !!props.title || !!slots.title);
</script>

<template>
  <div class="libci-desc-group">
    <h3 v-if="showTitle" class="libci-form-section__title libci-desc-group__title">
      <slot name="title">
        {{ title }}
      </slot>
    </h3>
    <NDescriptions bordered label-placement="left" size="small" v-bind="attrs">
      <slot />
    </NDescriptions>
  </div>
</template>

<style scoped>
.libci-desc-group + .libci-desc-group {
  margin-top: var(--space-section);
}

.libci-desc-group__title {
  align-items: center;
  display: flex;
  gap: var(--space-sm);
  margin: 0 0 var(--space-sm);
}

.libci-desc-group__title::before {
  background: var(--libci-color-primary);
  border-radius: var(--radius-xs);
  content: "";
  height: 11px;
  width: 3px;
}
</style>
