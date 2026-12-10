<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { AppError } from "@/shared/contract";
import IconLucideChevronDown from "~icons/lucide/chevron-down";
import LcInlineError from "@/shared/components/ui/LcInlineError.vue";
import LoadingDotsFade from "@/shared/components/ui/LoadingDotsFade.vue";

defineOptions({ name: "LoadMoreBar" });

const props = withDefaults(
  defineProps<{
    hasMore: boolean;
    label: string;
    loading?: boolean;
    error?: AppError | null;
    count?: string;
  }>(),
  { loading: false, error: null, count: undefined },
);

const emit = defineEmits<{ load: [] }>();
</script>

<template>
  <div v-if="hasMore || error" class="libci-load-more">
    <ActionButton
      :aria-busy="loading || undefined"
      :disabled="loading"
      :icon="loading ? LoadingDotsFade : IconLucideChevronDown"
      :label="label"
      size="small"
      type="tertiary"
      @click="emit('load')"
    />

    <LcInlineError v-if="error" :error="error" />
    <p v-else-if="count" class="libci-text-note libci-text-note--flush">
      {{ count }}
    </p>
  </div>
</template>

<style scoped>
.libci-load-more {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: var(--space-xs);
  margin-top: var(--space-md);
}
</style>
