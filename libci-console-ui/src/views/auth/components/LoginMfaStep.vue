<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { AppError } from "@/shared/contract";
import { NIcon } from "naive-ui";
import IconLucideShieldCheck from "~icons/lucide/shield-check";
import { MFA_CODE_LENGTH } from "@/shared/form/mfaCode";
import LoadingDotsFade from "@/shared/components/ui/LoadingDotsFade.vue";

defineOptions({ name: "LoginMfaStep" });

const props = defineProps<{
  loading: boolean;
  error: AppError | null;
}>();
const emit = defineEmits<{ (e: "submit", code: string): void; (e: "back"): void }>();
const { t } = useI18n();

const code = ref<string[]>([]);
const complete = computed(() => code.value.length === MFA_CODE_LENGTH);

function submit() {
  if (complete.value) {
    emit("submit", code.value.join(""));
  }
}
</script>

<template>
  <NForm class="libci-status-fade-in" label-placement="top" @submit.prevent="submit">
    <div class="login-mfa__head">
      <span class="login-mfa__badge">
        <NIcon :size="20"><IconLucideShieldCheck /></NIcon>
      </span>
      <div class="login-mfa__titles">
        <h2 class="login-mfa__title">{{ t("feat.auth.mfa.title") }}</h2>
        <p class="login-mfa__subtitle">{{ t("feat.auth.mfa.hint") }}</p>
      </div>
    </div>
    <LcFormErrorTip v-if="props.error" :error="props.error" />
    <LcFormItem :label="t('base.props.verificationCode')">
      <MfaCodeInput v-model="code" :error="props.error" data-test="login-mfa-code" size="large" @complete="submit" />
    </LcFormItem>
    <div class="login-mfa__actions">
      <NButton data-test="login-mfa-back" quaternary @click="emit('back')">
        {{ t("feat.auth.mfa.back") }}
      </NButton>
      <NButton
        :aria-busy="props.loading || undefined"
        :disabled="!complete"
        attr-type="submit"
        data-test="login-mfa-submit"
        size="large"
        type="primary"
      >
        <template v-if="props.loading" #icon>
          <LoadingDotsFade :size="18" />
        </template>
        {{ t("feat.auth.mfa.submit") }}
      </NButton>
    </div>
  </NForm>
</template>

<style scoped>
.login-mfa__head {
  display: flex;
  align-items: flex-start;
  gap: var(--space-md);
  margin-bottom: var(--space-lg);
}

.login-mfa__badge {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 44px;
  height: 44px;
  flex-shrink: 0;
  border-radius: var(--radius-xl);
  background: var(--libci-color-primary-soft);
  color: var(--libci-color-primary);
}

.login-mfa__titles {
  min-width: 0;
}

.login-mfa__title {
  margin: 0;
  font-size: var(--text-lg);
  font-weight: 600;
  line-height: 1.3;
  color: var(--libci-color-text-primary);
}

.login-mfa__subtitle {
  margin: var(--space-2) 0 0;
  font-size: var(--text-base);
  color: var(--libci-color-text-tertiary);
}

.login-mfa__actions {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-sm);
  margin-top: var(--space-md);
}
</style>
