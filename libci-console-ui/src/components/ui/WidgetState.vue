<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { ActionHandler, AppError } from "@/shared/contract";
import IconLucideInbox from "~icons/lucide/inbox";
import IconLucideRefreshCw from "~icons/lucide/refresh-cw";
import LoadingBars from "@/shared/components/ui/LoadingBars.vue";
import { resolveErrorMessage } from "@/shared/i18n/errors";

defineOptions({ name: "WidgetState" });

const props = withDefaults(
  defineProps<{
    kind: "loading" | "error" | "empty";
    /** Failure reason: the text resolves from the `error.<code>` entry, falling back to its message. */
    error?: AppError | null;
    /** Explicit text (required for empty); when given, overrides the default message derived from `kind`. */
    message?: string;
    retry?: ActionHandler;
    center?: boolean;
  }>(),
  { error: null, message: undefined, retry: undefined, center: false },
);

const { t } = useI18n();

const text = computed(() => {
  if (props.message) {
    return props.message;
  }
  if (props.kind !== "error") {
    return "";
  }
  return props.error ? resolveErrorMessage(props.error.code, props.error.message) : t("cmp.state.loadFailed");
});
</script>

<template>
  <div
    :aria-live="kind === 'error' ? 'assertive' : 'polite'"
    :class="{
      'libci-widget-state--empty': kind === 'empty',
      'libci-widget-state--error': kind === 'error',
      'libci-widget-state--center': center,
      'libci-widget-state--stack': center,
    }"
    :role="kind === 'error' ? 'alert' : 'status'"
    class="libci-widget-state"
  >
    <LoadingBars v-if="kind === 'loading'" />
    <span v-if="kind === 'empty'" aria-hidden="true" class="libci-empty-icon libci-widget-state__icon">
      <IconLucideInbox :size="18" />
    </span>
    <span v-if="text">{{ text }}</span>
    <ActionButton
      v-if="retry"
      :action="retry"
      :icon="IconLucideRefreshCw"
      :label="t('base.action.retry.label')"
      size="tiny"
      tone="info"
    />
    <slot name="actions" />
  </div>
</template>

<style scoped>
/* Only the variants are scoped here; the base .libci-widget-state class must stay global. */
.libci-widget-state--error {
  color: var(--libci-color-danger);
}

.libci-widget-state--empty {
  color: var(--libci-color-text-tertiary);
}

.libci-widget-state--center .libci-widget-state__icon {
  margin-bottom: var(--space-2);
}

.libci-widget-state--center {
  justify-content: center;
  text-align: center;
}

.libci-widget-state--stack {
  flex-direction: column;
}
</style>
