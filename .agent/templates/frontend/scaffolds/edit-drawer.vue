<!-- Edit drawer scaffold; replace Xxx placeholders before copying. -->
<script lang="ts" setup>
import type { XxxUpdateForm, XxxVO } from "@/api/schema";
import { XxxApi } from "@/api";
import { NForm, NInput } from "naive-ui";
import { useI18n } from "vue-i18n";
import IconLucideSave from "~icons/lucide/save";
import { useFeedback } from "@/shared/composables/useFeedback";
import { missingContextError } from "@/shared/http/error";
import { useFormAction } from "@/shared/form/useFormAction";
import { LC_FORM_MODEL_KEY, useFormModel } from "@/shared/form/useFormModel";
import { xxxEditSchema } from "@/validation";
import { computed, provide } from "vue";

defineOptions({ name: "XxxEditDrawer" });

const props = defineProps<{ entity: XxxVO | null }>();
const emit = defineEmits<{ (e: "saved"): void }>();
const show = defineModel<boolean>("show", { required: true });
const { message } = useFeedback();
const { t } = useI18n();

function emptyForm(): XxxUpdateForm {
  return {
    name: "",
    description: undefined,
  };
}

function toForm(vo: XxxVO): XxxUpdateForm {
  return {
    name: vo.name ?? "",
    description: vo.description ?? undefined,
  };
}

const form = useFormModel<XxxUpdateForm>({
  defaultValues: emptyForm,
  schema: xxxEditSchema,
  draft: {
    featureKey: "admin-xxx",
    id: () => `admin:xxx:${props.entity?.id ?? "new"}`,
  },
});
provide(LC_FORM_MODEL_KEY, form);

const title = computed(() => t("feat.xxxEdit.title", { name: form.value.name || "—" }));

function load() {
  const row = props.entity;
  if (!row) {
    return;
  }
  action.reset(toForm(row));
}

const action = useFormAction(form, {
  submit: values => {
    if (!props.entity?.id) {
      throw missingContextError("XxxEditDrawer: missing entity id");
    }
    return XxxApi.update({ id: props.entity.id, body: values });
  },
  onSuccess: () => {
    show.value = false;
    emit("saved");
    message({ kind: "success", message: t("feat.xxxEdit.feedback.updated.title") });
  },
});

const submitError = action.error;
const hosts = { form };
</script>

<template>
  <LcFormDrawer
    v-model:show="show"
    :error="submitError"
    :form="hosts.form"
    :load="load"
    :title="title"
    :width="560"
  >
    <NForm class="libci-form-sections" label-placement="top" @submit.prevent="action.submit">
      <section class="libci-form-section">
        <LcFormItem :label="t('base.props.name')" path="name">
          <NInput v-model:value="form.name" />
        </LcFormItem>
        <LcFormItem :label="t('base.props.description')" path="description">
          <NInput
            v-model:value="form.description"
            type="textarea"
            :autosize="{ minRows: 2, maxRows: 4 }"
          />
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
