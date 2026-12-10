<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import { missingContextError } from "@/shared/http/error";
import type { ProjectSpaceUpdateForm, ProjectSpaceVO } from "@/api/schema";
import { NForm, NInput } from "naive-ui";
import { useI18n } from "vue-i18n";
import IconLucideSave from "~icons/lucide/save";
import { AdminProjectSpacesApi } from "@/api";
import { LC_FORM_MODEL_KEY, useFormModel } from "@/shared/form/useFormModel";
import { useFeedback } from "@/shared/composables/useFeedback";
import { useFormAction } from "@/shared/form/useFormAction";
import { MAX_DESC_LENGTH, MAX_NAME_LENGTH, maxLength, requiredText } from "@/validation";

defineOptions({ name: "AdminSpaceEditDrawer" });

const props = defineProps<{ space: ProjectSpaceVO | null }>();
const emit = defineEmits<{ (e: "saved"): void }>();
const show = defineModel<boolean>("show", { required: true });
const { message } = useFeedback();
const { t } = useI18n();

const id = ref<number | null>(null);

function emptyForm(): ProjectSpaceUpdateForm {
  return { name: "", description: "" };
}

function toForm(row: ProjectSpaceVO): ProjectSpaceUpdateForm {
  return {
    name: row.name,
    description: row.description ?? "",
  };
}

const form = useFormModel<ProjectSpaceUpdateForm>({
  defaultValues: emptyForm,
  schema: {
    name: [requiredText("base.props.name"), maxLength(MAX_NAME_LENGTH, "base.props.name")],
    description: [maxLength(MAX_DESC_LENGTH, "base.props.description")],
  },
  draft: {
    featureKey: "admin-space",
    id: () => `${props.space?.id ?? "new"}`,
  },
});
provide(LC_FORM_MODEL_KEY, form);

const action = useFormAction(form, {
  submit: (f: ProjectSpaceUpdateForm) => {
    if (id.value == null) {
      throw missingContextError("space drawer: missing space id");
    }
    return AdminProjectSpacesApi.update({ id: id.value, body: f });
  },
  onSuccess: () => {
    show.value = false;
    emit("saved");
    message({ kind: "success", message: t("feat.spaceEdit.feedback.updated.title") });
  },
});

const submitError = action.error;

function load() {
  const row = props.space;
  if (!row) {
    return;
  }
  id.value = row.id;
  action.reset(toForm(row));
}

const hosts = { form };
</script>

<template>
  <LcFormDrawer
    v-model:show="show"
    :error="submitError"
    :form="hosts.form"
    :load="load"
    :title="t('feat.spaceEdit.title')"
    :width="480"
  >
    <NForm class="libci-form-sections" label-placement="top" @submit.prevent="action.submit">
      <section class="libci-form-section">
        <LcFormItem :label="t('base.props.name')" path="name">
          <NInput v-model:value="form.name" />
        </LcFormItem>
        <LcFormItem :label="t('base.props.description')" path="description">
          <NInput v-model:value="form.description" :autosize="{ minRows: 2, maxRows: 4 }" type="textarea" />
        </LcFormItem>
      </section>
    </NForm>
    <template #footer>
      <ActionButton :action="action.submit" :icon="IconLucideSave" size="medium" tone="brand">
        {{ t("base.action.save.label") }}
      </ActionButton>
    </template>
  </LcFormDrawer>
</template>
