<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { AppError } from "@/shared/contract";
import { NButton } from "naive-ui";
import { computed } from "vue";
import { resolveErrorMessage } from "@/shared/i18n/errors";

const props = defineProps<{
  /** AppError source: message is resolved through the shared error dictionary. */
  error?: AppError | null;
  /** Plain validation message when there is no AppError (e.g. local regex check). */
  message?: string;
  id?: string;
  retry?: () => void;
}>();

const { t } = useI18n();
const text = computed(() =>
  props.error ? resolveErrorMessage(props.error.code, props.error.message) : (props.message ?? ""),
);
const canRetry = computed(() => !!props.retry && (props.error ? props.error.retryable : true));
</script>

<template>
  <span :id="id" class="libci-inline-error" role="alert">
    <span class="libci-inline-error__msg">{{ text }}</span>
    <NButton v-if="canRetry" size="tiny" text type="error" @click="retry">
      {{ t("base.action.retry.label") }}
    </NButton>
  </span>
</template>
