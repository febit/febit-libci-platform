<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { MfaCodeForm, MfaEnrollVO } from "@/api/schema";
import { NAlert, NForm, NIcon, NModal, NQrCode, NSpin } from "naive-ui";
import IconLucideShieldCheck from "~icons/lucide/shield-check";
import IconLucideShieldOff from "~icons/lucide/shield-off";
import { UserMfaApi } from "@/api";
import { LC_FORM_MODEL_KEY } from "@/shared/form/useFormModel";
import { MFA_CODE_LENGTH, useMfaCodeForm } from "@/shared/form/mfaCode";
import { useFormAction } from "@/shared/form/useFormAction";
import { useMutation } from "@/shared/composables/useMutation";

defineOptions({ name: "ProfileMfaModal" });

const props = defineProps<{
  /** Enabling walks through enrollment; disabling only confirms with a current code. */
  mode: "enable" | "disable";
}>();
const emit = defineEmits<{ (e: "done"): void }>();
const show = defineModel<boolean>("show", { required: true });
const { t } = useI18n();

const isEnable = computed(() => props.mode === "enable");

const form = useMfaCodeForm();
provide(LC_FORM_MODEL_KEY, form);

const secret = ref("");
const otpauthUri = ref("");
const enroll = useMutation<void, MfaEnrollVO>(async () => UserMfaApi.enroll());

const action = useFormAction<{ code: string[] }, MfaCodeForm, void>(form, {
  submit: (body: MfaCodeForm): Promise<void> =>
    isEnable.value ? UserMfaApi.enable({ body }) : UserMfaApi.disable({ body }),
  build: (draft): MfaCodeForm => ({ code: draft.code.join("") }),
  onSuccess: () => {
    show.value = false;
    emit("done");
  },
});
const submitError = action.error;

// The secret is handed out once and cannot be re-read, so it is fetched as the dialog opens.
async function onOpen() {
  action.reset();
  secret.value = "";
  otpauthUri.value = "";
  if (!isEnable.value) {
    return;
  }
  const res = await enroll.run();
  if (!res.ok) {
    return;
  }
  secret.value = res.data.secret;
  otpauthUri.value = res.data.otpauthUri;
}
</script>

<template>
  <NModal v-model:show="show" preset="card" style="width: var(--content-card)" @after-enter="onOpen">
    <template #header>
      <span class="profile-mfa-modal__title">
        <NIcon :class="isEnable ? 'is-enable' : 'is-disable'" :size="18">
          <IconLucideShieldCheck v-if="isEnable" />
          <IconLucideShieldOff v-else />
        </NIcon>
        {{ t(isEnable ? "feat.home.profile.mfa.enroll.title" : "feat.home.profile.mfa.disable.title") }}
      </span>
    </template>
    <NAlert :bordered="false" class="profile-mfa__notice" type="info">
      {{ t(isEnable ? "feat.home.profile.mfa.enroll.desc" : "feat.home.profile.mfa.disable.desc") }}
    </NAlert>

    <template v-if="isEnable">
      <div class="profile-mfa__qr-card">
        <NSpin :show="enroll.loading.value">
          <NQrCode v-if="otpauthUri" :size="176" :value="otpauthUri" />
          <div v-else class="profile-mfa__qr-slot" />
        </NSpin>
      </div>
      <LcFormItem :label="t('feat.home.profile.mfa.enroll.props.secret.label')" flex>
        <CopyableText :value="secret" mono />
        <p class="libci-form-hint">
          {{ t("feat.home.profile.mfa.enroll.secretHint") }}
        </p>
      </LcFormItem>
    </template>

    <NForm label-placement="top" @submit.prevent="action.submit">
      <LcFormItem :label="t('base.props.verificationCode')" path="code">
        <MfaCodeInput v-model="form.code" :error="submitError" @complete="action.submit" />
      </LcFormItem>
      <LcFormErrorTip v-if="submitError" :error="submitError" />
      <div class="libci-form__actions libci-form__actions--dialog">
        <ActionButton tone="neutral" @click="show = false">
          {{ t("base.action.cancel.label") }}
        </ActionButton>
        <ActionButton
          :action="action.submit"
          :disabled="form.code.length !== MFA_CODE_LENGTH"
          :tone="isEnable ? 'brand' : 'danger'"
          size="medium"
        >
          {{ t(isEnable ? "feat.home.profile.mfa.enroll.confirm" : "feat.home.profile.mfa.disable.confirm") }}
        </ActionButton>
      </div>
    </NForm>
  </NModal>
</template>

<style scoped>
.profile-mfa-modal__title {
  display: inline-flex;
  align-items: center;
  gap: var(--space-2);
}

.profile-mfa-modal__title .is-enable {
  color: var(--libci-color-primary);
}

.profile-mfa-modal__title .is-disable {
  color: var(--libci-color-danger);
}

.profile-mfa__notice {
  margin-bottom: var(--space-md);
}

.profile-mfa__qr-card {
  display: flex;
  justify-content: center;
  padding: var(--space-lg);
  margin-bottom: var(--space-md);
  background: var(--libci-color-surface-bg);
  border: 1px solid var(--libci-color-border);
  border-radius: var(--radius-xl);
}

.profile-mfa__qr-slot {
  width: 176px;
  height: 176px;
}
</style>
