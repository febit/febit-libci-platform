<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { Slot } from "vue";
import { computed, inject, onMounted, useAttrs } from "vue";
import { NFormItem } from "naive-ui";
import { topHint } from "@/shared/form/formSchema";
import { LC_FORM_HIGHLIGHT_CHANGED_KEY, LC_FORM_MODEL_KEY } from "@/shared/form/useFormModel";
import { logger } from "@/shared/utils/logger";

const props = withDefaults(
  defineProps<{
    path?: string;
    label?: string;
    display?: boolean;
    required?: boolean;
    flex?: boolean;
  }>(),
  { display: false, flex: false },
);

defineSlots<{
  label?: Slot;
  default?: Slot;
}>();

const ctx = inject(LC_FORM_MODEL_KEY, null);
const highlightChangedInDrawer = inject(LC_FORM_HIGHLIGHT_CHANGED_KEY, false);
const attrs = useAttrs();

onMounted(() => {
  if (import.meta.env.DEV && props.path && !props.display && !ctx) {
    logger.warn(
      "form",
      `LcFormItem path="${props.path}" 缺少宿主表单：未在表单根的 provide(${LC_FORM_MODEL_KEY.description}) 作用域内，校验反馈将静默失效。`,
    );
  }
});

// NInput validation-status accepts error / warning / success only: info renders copy without a status.
const STATUS_BY_SEVERITY = {
  error: "error",
  warning: "warning",
  info: undefined,
} as const;

const hint = computed(() => {
  if (!ctx || !props.path) {
    return undefined;
  }
  return topHint(ctx.validation.hints[props.path]);
});

const resolvedRequired = computed(() => {
  if (props.display) {
    return false;
  }
  if (props.required === true) {
    return true;
  }
  if (ctx && props.path) {
    return ctx.validation.required.includes(props.path);
  }
  return false;
});

const explicitShowFeedbackFalse = computed(() => attrs["show-feedback"] === false || attrs.showFeedback === false);
const canInjectFeedback = computed(() => !!ctx && !props.display && !explicitShowFeedbackFalse.value && !!hint.value);

const changed = computed(
  () =>
    !!props.path
    && !props.display
    && (ctx?.highlightChanged || highlightChangedInDrawer)
    && (ctx?.isDirty?.(props.path) ?? false),
);

const bindings = computed<Record<string, unknown>>(() => {
  const b: Record<string, unknown> = { ...attrs };
  b.path = props.path;
  b.label = props.label;
  if (props.display) {
    b.showFeedback = false;
  } else if (canInjectFeedback.value && hint.value) {
    b.feedback = hint.value.message;
    const status = STATUS_BY_SEVERITY[hint.value.severity];
    if (status) {
      b.validationStatus = status;
    }
    b.showFeedback = true;
  } else if (!("show-feedback" in attrs) && !("showFeedback" in attrs)) {
    b.showFeedback = false;
  }
  b.required = resolvedRequired.value;
  return b;
});
</script>

<template>
  <NFormItem :class="{ 'libci-input--changed': changed }" v-bind="bindings">
    <template v-if="$slots.label" #label>
      <slot name="label" />
    </template>
    <div v-if="flex" class="libci-col">
      <slot />
    </div>
    <slot v-else />
  </NFormItem>
</template>
