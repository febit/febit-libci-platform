<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import { missingContextError } from "@/shared/http/error";
import type { AccountCreateForm, AccountUpdateForm, AccountVO } from "@/api/schema";
import type { FormSchema } from "@/validation";
import { accountCreateSchema, accountEditSchema } from "@/validation";
import { NForm, NInput } from "naive-ui";
import IconLucideSave from "~icons/lucide/save";
import IconLucideUserPlus from "~icons/lucide/user-plus";
import { AdminAccountsApi } from "@/api";
import { LC_FORM_MODEL_KEY, useFormModel } from "@/shared/form/useFormModel";
import { useFeedback } from "@/shared/composables/useFeedback";
import { useFormAction } from "@/shared/form/useFormAction";
import { ENUMS } from "@/components/meta/enums";
import { NO_AUTOFILL_INPUT_PROPS, NO_AUTOFILL_PASSWORD_INPUT_PROPS, useAutofillGuard } from "@/shared/form";
import { useAccountBriefStore } from "@/stores/accountBrief";

defineOptions({ name: "AdminAccountDrawer" });

const accountBriefs = useAccountBriefStore();

const props = defineProps<{ account?: AccountVO | null }>();

const emit = defineEmits<{ (e: "saved"): void }>();
const show = defineModel<boolean>("show", { required: true });
const { message } = useFeedback();
const { t } = useI18n();

const isEdit = computed(() => !!props.account);

// Browsers autofill password fields by a "login form" heuristic: must be blocked.
const { readonly: noAutofillReadonly, release: releaseAutofill } = useAutofillGuard();

function emptyForm(): AccountCreateForm {
  return {
    username: "",
    displayName: "",
    password: "",
    status: "ACTIVE",
    kind: "USER",
  };
}

function toForm(row: AccountVO): AccountCreateForm {
  return {
    username: row.username ?? "",
    displayName: row.displayName ?? "",
    password: "",
    status: row.status ?? "ACTIVE",
    kind: row.kind ?? "USER",
  };
}

const accountSchema = computed<FormSchema>(() => (isEdit.value ? accountEditSchema : accountCreateSchema));

const form = useFormModel<AccountCreateForm>({
  defaultValues: emptyForm,
  schema: accountSchema,
  draft: {
    featureKey: "admin-account",
    id: () => `${props.account?.id ?? "new"}`,
    sensitiveKeys: ["password"],
  },
});
provide(LC_FORM_MODEL_KEY, form);

type AccountPayload = AccountCreateForm | AccountUpdateForm;

const personalTokens = computed(() => [form.value.username, form.value.displayName]);

const action = useFormAction<AccountCreateForm, AccountPayload, AccountVO | undefined>(form, {
  build: (f): AccountPayload => {
    if (isEdit.value) {
      return { displayName: f.displayName };
    }
    return {
      username: f.username,
      displayName: f.displayName,
      status: f.status,
      kind: f.kind,
      password: f.password,
    };
  },
  submit: async (body: AccountPayload): Promise<AccountVO | undefined> => {
    if (isEdit.value) {
      const id = props.account?.id;
      if (id == null) {
        throw missingContextError("account drawer: missing account id");
      }
      return await AdminAccountsApi.update({ id, body });
    }
    return await AdminAccountsApi.create({ body: body as AccountCreateForm });
  },
  onSuccess: saved => {
    if (saved?.id != null && saved.username != null) {
      // The new account may have been cached as "missing" by an earlier brief lookup.
      accountBriefs.seed({
        id: saved.id,
        username: saved.username,
        displayName: saved.displayName,
        status: saved.status,
        kind: saved.kind,
        avatarRevision: saved.avatarRevision,
      });
      accountBriefs.invalidate(saved.id);
    }
    show.value = false;
    emit("saved");
    message({
      kind: "success",
      message: t(isEdit.value ? "entity.account.feedback.updated.title" : "feat.accountCreate.feedback.created.title"),
    });
  },
});

function load() {
  const row = props.account;
  action.reset(row ? toForm(row) : undefined);
}

const title = computed(() =>
  isEdit.value
    ? t("feat.accountEdit.title", { name: props.account?.displayName || "—" })
    : t("feat.accountCreate.title"),
);
const footerIcon = computed(() => (isEdit.value ? IconLucideSave : IconLucideUserPlus));
const footerLabel = computed(() => (isEdit.value ? t("base.action.save.label") : t("base.action.create.label")));
const hosts = { form };
</script>

<template>
  <LcFormDrawer
    v-model:show="show"
    :error="action.error.value"
    :form="hosts.form"
    :load="load"
    :title="title"
    :width="480"
  >
    <div v-if="isEdit && account" class="libci-account-meta">
      <span>{{ t("base.props.createdAt") }}：<RelativeTime :value="account.createdAt" /></span>
      <span>{{ t("feat.accountEdit.updatedLabel") }}：<RelativeTime :value="account.updatedAt" /></span>
    </div>
    <NForm autocomplete="off" class="libci-form-sections" label-placement="top" @submit.prevent="action.submit">
      <section class="libci-form-section">
        <LcFormItem :label="t('base.props.username')" path="username">
          <NInput
            v-model:value="form.username"
            :disabled="isEdit"
            :input-props="NO_AUTOFILL_INPUT_PROPS"
            :placeholder="t('entity.account.props.username.placeholder')"
            :readonly="noAutofillReadonly"
            @focus="releaseAutofill"
          />
        </LcFormItem>
        <LcFormItem :label="t('base.props.displayName')" path="displayName">
          <NInput
            v-model:value="form.displayName"
            :input-props="NO_AUTOFILL_INPUT_PROPS"
            :placeholder="t('entity.account.props.displayName.placeholder')"
            :readonly="noAutofillReadonly"
            @focus="releaseAutofill"
          />
        </LcFormItem>
        <template v-if="!isEdit">
          <LcFormItem :label="t('entity.account.props.password.label')" flex path="password">
            <NInput
              v-model:value="form.password"
              :input-props="NO_AUTOFILL_PASSWORD_INPUT_PROPS"
              :placeholder="t('entity.account.props.password.placeholder')"
              :readonly="noAutofillReadonly"
              show-password-on="click"
              type="password"
              @focus="releaseAutofill"
            />
            <PasswordStrength :password="form.password" :personal="personalTokens" />
          </LcFormItem>
          <LcFormItem :label="t('entity.account.props.kind.label')" path="kind">
            <EnumRadio v-model="form.kind" :options="ENUMS.accountKind" name="accountKind" />
          </LcFormItem>
        </template>
      </section>
    </NForm>
    <template #footer>
      <ActionButton :action="action.submit" :icon="footerIcon" size="medium" tone="brand">
        {{ footerLabel }}
      </ActionButton>
    </template>
  </LcFormDrawer>
</template>
