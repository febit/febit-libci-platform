<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { AppError } from "@/shared/contract";
import { NIcon } from "naive-ui";

import { computed } from "vue";
import { resolveErrorMessage } from "@/shared/i18n/errors";

const props = defineProps<{
  error: AppError;
}>();

const text = computed(() => resolveErrorMessage(props.error.code, props.error.message));
</script>

<template>
  <div class="libci-form-error-tip" role="alert">
    <NIcon :size="16" class="libci-form-error-tip__icon">
      <IconLucideAlertTriangle />
    </NIcon>
    <span class="libci-form-error-tip__msg">{{ text }}</span>
  </div>
</template>

<style scoped>
.libci-form-error-tip {
  display: flex;
  align-items: flex-start;
  flex-wrap: wrap;
  gap: var(--space-sm);
  margin-bottom: var(--space-md);
  padding: var(--space-sm) var(--space-md);
  border: 1px solid var(--libci-color-danger);
  border-radius: var(--radius-md);
  background: var(--libci-color-danger-bg);
  color: var(--libci-color-danger);
  font-size: var(--text-md);
  line-height: 1.5;
}

.libci-form-error-tip__icon {
  flex: none;
  margin-top: var(--space-2);
}

.libci-form-error-tip__msg {
  flex: 1;
  min-width: 0;
  overflow-wrap: anywhere;
}
</style>
