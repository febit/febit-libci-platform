<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import { missingContextError } from "@/shared/http/error";
import { NAlert, NInput, NModal } from "naive-ui";
import { useI18n } from "vue-i18n";
import IconLucideKeyRound from "~icons/lucide/key-round";
import { AdminAccountsApi } from "@/api";
import { NO_AUTOFILL_PASSWORD_INPUT_PROPS, useAutofillGuard } from "@/shared/form";
import { LC_FORM_MODEL_KEY, useFormModel } from "@/shared/form/useFormModel";
import { useFeedback } from "@/shared/composables/useFeedback";
import { useFormAction } from "@/shared/form/useFormAction";
import { MAX_PASSWORD_LENGTH, maxLength, requiredText } from "@/validation";

defineOptions({ name: "AdminAccountResetModal" });

const props = defineProps<{
  accountId: number | null;
  username: string;
}>();
const emit = defineEmits<{ (e: "reset"): void }>();
const show = defineModel<boolean>("show", { required: true });
const { t } = useI18n();
const feedback = useFeedback();
const { readonly: noAutofillReadonly, release: releaseAutofill } = useAutofillGuard();

const form = useFormModel({
  defaultValues: () => ({ password: "" }),
  schema: {
    password: [
      requiredText("entity.account.props.newPassword.label"),
      maxLength(MAX_PASSWORD_LENGTH, "entity.account.props.newPassword.label"),
    ],
  },
});
provide(LC_FORM_MODEL_KEY, form);

const action = useFormAction(form, {
  submit: (values: { password: string }): Promise<void> => {
    if (props.accountId == null) {
      throw missingContextError("account reset: missing account id");
    }
    return AdminAccountsApi.resetPassword({ id: props.accountId, body: { password: values.password } });
  },
  onSuccess: () => {
    show.value = false;
    feedback.message({ kind: "success", message: t("feat.account.resetDone") });
    emit("reset");
  },
});
const submitError = action.error;

function onOpen() {
  action.reset();
}
</script>

<template>
  <NModal
    v-model:show="show"
    :title="t('feat.account.resetTitle')"
    preset="card"
    style="width: var(--content-card)"
    @after-enter="onOpen"
  >
    <NAlert :bordered="false" class="libci-account-reset__hint" type="warning">
      {{ t("feat.account.resetDesc", { username }) }}
    </NAlert>
    <NForm autocomplete="off" label-placement="top" @submit.prevent="action.submit">
      <LcFormItem :label="t('entity.account.props.newPassword.label')" path="password">
        <NInput
          v-model:value="form.password"
          :input-props="NO_AUTOFILL_PASSWORD_INPUT_PROPS"
          :placeholder="t('entity.account.props.newPassword.placeholder')"
          :readonly="noAutofillReadonly"
          show-password-on="click"
          type="password"
          @focus="releaseAutofill"
        />
      </LcFormItem>
      <LcFormErrorTip v-if="submitError" :error="submitError" />
      <div class="libci-form__actions libci-form__actions--dialog">
        <ActionButton :action="action.submit" :icon="IconLucideKeyRound" size="medium" tone="warning">
          {{ t("base.action.reset.label") }}
        </ActionButton>
      </div>
    </NForm>
  </NModal>
</template>

<style scoped>
.libci-account-reset__hint {
  margin-bottom: var(--space-md);
}
</style>
