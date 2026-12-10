<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import LoadingBars from "./LoadingBars.vue";

defineOptions({ name: "SelectEmpty" });

const props = withDefaults(
  defineProps<{
    /** Dropdown data still in flight: renders the glyph instead of the "no options" copy. */
    loading?: boolean;
    /** Replaces the default copy when the dropdown is simply empty (e.g. a remote search hint). */
    message?: string;
  }>(),
  { loading: false, message: undefined },
);

const { t } = useI18n();

const text = computed(() => props.message ?? t("cmp.selects.empty"));
</script>

<template>
  <div class="libci-select-empty" role="status">
    <template v-if="loading">
      <LoadingBars :size="20" />
      <span class="libci-sr-only">{{ t("cmp.state.loading") }}</span>
    </template>
    <span v-else>{{ text }}</span>
  </div>
</template>

<style scoped>
/* Dropdown empty cell: only the glyph carries the delayed fade (LoadingBars); "no options" appears at once. */
.libci-select-empty {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: var(--space-sm);
  padding: var(--space-md) var(--space-10);
  color: var(--libci-color-text-tertiary);
  font-size: var(--text-base);
}
</style>
