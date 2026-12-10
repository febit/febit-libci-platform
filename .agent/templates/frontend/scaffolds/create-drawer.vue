<!-- Create drawer scaffold; replace Xxx placeholders before copying. -->
<script lang="ts" setup>
import type { XxxCreateForm } from "@/api/schema";
import { XxxApi } from "@/api";
import { NForm, NInput } from "naive-ui";
import { useI18n } from "vue-i18n";
import IconLucidePlus from "~icons/lucide/plus";
import { useBus } from "@/shared/composables/useBus";
import { useFeedback } from "@/shared/composables/useFeedback";
import { useFormAction } from "@/shared/form/useFormAction";
import { LC_FORM_MODEL_KEY, useFormModel } from "@/shared/form/useFormModel";
import { xxxCreateSchema, slugify } from "@/validation";
import { computed, provide } from "vue";

defineOptions({ name: "XxxCreateDrawer" });

const show = defineModel<boolean>("show", { required: true });
const bus = useBus();
const { message } = useFeedback();
const { t } = useI18n();

const title = computed(() => t("feat.xxxCreate.title"));

function emptyForm(): XxxCreateForm {
  return {
    name: "",
    path: "",
    description: undefined,
  };
}

const form = useFormModel<XxxCreateForm>({
  defaultValues: emptyForm,
  schema: xxxCreateSchema,
  draft: {
    featureKey: "admin-xxx",
    id: () => "admin:xxx:new",
  },
});
provide(LC_FORM_MODEL_KEY, form);

function load() {
  form.reset();
}

const action = useFormAction(form, {
  submit: values => XxxApi.create({ body: values }),
  build: values => ({ ...values, path: values.path || slugify(values.name) }),
  onSuccess: () => {
    show.value = false;
    message({ kind: "success", message: t("feat.xxxCreate.feedback.created.title") });
    // TODO: choose the affected DataChangeEvents topic; current topics are space/project.
    bus.dataChange.emit("space");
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
        <LcFormItem :label="t('base.props.path')" path="path">
          <NInput v-model:value="form.path" />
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
      <ActionButton :action="action.submit" :icon="IconLucidePlus" size="medium" tone="brand">
        {{ t("base.action.create.label") }}
      </ActionButton>
    </template>
  </LcFormDrawer>
</template>
