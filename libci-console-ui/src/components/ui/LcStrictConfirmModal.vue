<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { Component } from "vue";
import { computed, ref } from "vue";
import type { AppError } from "@/shared/contract";
import { NForm, NInput, NModal } from "naive-ui";
import ActionButton from "@/components/ui/ActionButton.vue";
import { isStrictConfirmMatched } from "@/domain/confirm";
import LcFormErrorTip from "@/shared/form/LcFormErrorTip.vue";
import LcFormItem from "@/shared/form/LcFormItem.vue";

defineOptions({ name: "LcStrictConfirmModal" });

const props = withDefaults(
  defineProps<{
    title: string;
    expected: string;
    fieldLabel: string;
    fieldHint?: string;
    mismatchMessage: string;
    confirmTooltip: string;
    confirmLabel: string;
    message?: string;
    error?: AppError | null;
    icon?: Component;
    tone?: "danger" | "warning";
    action: () => Promise<unknown>;
  }>(),
  { fieldHint: "", message: "", error: null, icon: undefined, tone: "danger" },
);

const show = defineModel<boolean>("show", { required: true });

const text = ref("");

const matched = computed(() => isStrictConfirmMatched(text.value, props.expected));
const mismatch = computed(() => {
  const input = text.value.trim();
  return input && !matched.value ? props.mismatchMessage : "";
});

function reset(): void {
  text.value = "";
}

async function confirm(): Promise<unknown> {
  if (!matched.value) {
    return false;
  }
  return await props.action();
}
</script>

<template>
  <NModal v-model:show="show" :title="title" preset="card" style="width: var(--content-card)" @after-enter="reset">
    <p v-if="message" class="libci-danger-text">
      {{ message }}
    </p>

    <slot />

    <NForm label-placement="top">
      <LcFormItem :feedback="mismatch" :show-feedback="!!mismatch" :validation-status="mismatch ? 'error' : undefined">
        <template #label>
          <div class="libci-form-field-label">
            <span>{{ fieldLabel }}</span>
            <small v-if="fieldHint">{{ fieldHint }}</small>
          </div>
        </template>
        <NInput v-model:value="text" :placeholder="expected" />
      </LcFormItem>
    </NForm>

    <LcFormErrorTip v-if="error" :error="error" />

    <!-- Extra recovery actions the caller wants next to the failure (e.g. "go fix the members"). -->
    <slot name="after-error" />

    <div class="libci-form__actions">
      <ActionButton
        :access-decision="() => (matched ? true : confirmTooltip)"
        :action="confirm"
        :icon="icon"
        :tone="tone"
        size="medium"
      >
        {{ confirmLabel }}
      </ActionButton>
    </div>
  </NModal>
</template>
