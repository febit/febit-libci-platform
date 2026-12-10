<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { InputOtpInst } from "naive-ui";
import type { AppError } from "@/shared/contract";
import { nextTick, onMounted, ref, watch } from "vue";
import { MFA_CODE_LENGTH } from "./mfaCode";

defineOptions({ name: "MfaCodeInput" });

const props = withDefaults(
  defineProps<{
    error?: AppError | null;
    length?: number;
  }>(),
  { error: null, length: MFA_CODE_LENGTH },
);

const code = defineModel<string[]>({ required: true });
const emit = defineEmits<{ (e: "complete"): void }>();

const otpRef = ref<InputOtpInst | null>(null);

onMounted(async () => {
  await nextTick();
  otpRef.value?.focusOnChar(0);
});

watch(
  () => props.error,
  error => {
    if (error) {
      code.value = [];
      // Clearing without refocusing leaves the user with no cursor and no obvious next action.
      void nextTick(() => otpRef.value?.focusOnChar(0));
    }
  },
);
</script>

<template>
  <NInputOtp
    ref="otpRef"
    v-model:value="code"
    :length="props.length"
    :status="props.error ? 'error' : undefined"
    @finish="emit('complete')"
  />
</template>
