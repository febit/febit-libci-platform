<!-- Cross-field validation sample; add the feat.account email/phone/mismatch/contact keys to both locales before use. -->
<script lang="ts" setup>
import { provide } from "vue";
import { useI18n } from "vue-i18n";
import {
  LC_FORM_MODEL_KEY,
  useFormModel,
  type ConstraintRule,
  type FieldHints,
} from "@/shared/form/useFormModel";

const { t } = useI18n();

interface AccountForm {
  email: string;
  phone: string;
  password: string;
  confirmPassword: string;
}

const matchPassword: ConstraintRule<AccountForm> = {
  id: "matchPassword",
  validate: (data): FieldHints =>
    data.confirmPassword && data.confirmPassword !== data.password
      ? {
          confirmPassword: [
            {
              severity: "error",
              message: t("feat.account.props.confirmPassword.mismatch"),
              source: "manual",
            },
          ],
        }
      : {},
};

const contactAtLeastOne: ConstraintRule<AccountForm> = {
  id: "contactAtLeastOne",
  validate: (data): FieldHints => {
    if (data.email || data.phone) {
      return {};
    }
    const message = t("feat.account.props.contact.required");
    return {
      email: [{ severity: "error", message, source: "manual" }],
      phone: [{ severity: "error", message, source: "manual" }],
    };
  },
};

const form = useFormModel<AccountForm>({
  defaultValues: () => ({ email: "", phone: "", password: "", confirmPassword: "" }),
  constraints: [matchPassword, contactAtLeastOne],
});
provide(LC_FORM_MODEL_KEY, form);
</script>

<template>
  <NForm label-placement="top">
    <LcFormItem :label="t('feat.account.props.email')" path="email">
      <NInput v-model:value="form.email" />
    </LcFormItem>
    <LcFormItem :label="t('feat.account.props.phone')" path="phone">
      <NInput v-model:value="form.phone" />
    </LcFormItem>
    <LcFormItem :label="t('entity.account.props.password.label')" path="password">
      <NInput v-model:value="form.password" type="password" />
    </LcFormItem>
    <LcFormItem :label="t('entity.account.props.confirmPassword.label')" path="confirmPassword">
      <NInput v-model:value="form.confirmPassword" type="password" />
    </LcFormItem>
  </NForm>
</template>
