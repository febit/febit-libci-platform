<!-- Persistent page form scaffold with initial loading and visible fetch failures. -->
<script lang="ts" setup>
import { onMounted, provide, watch } from "vue";
import type { XxxSettingsForm, XxxSettingsVO } from "@/api/schema";
import { XxxApi } from "@/api";
import { NForm, NInput } from "naive-ui";
import { useI18n } from "vue-i18n";
import IconLucideSave from "~icons/lucide/save";
import { useProjectScope } from "@/composables";
import { ProjScope } from "@/domain/project-scopes";
import { useFetch, useFetchView } from "@/shared/composables/useFetch";
import { useFeedback } from "@/shared/composables/useFeedback";
import { useFormAction } from "@/shared/form/useFormAction";
import { LC_FORM_MODEL_KEY, useFormModel } from "@/shared/form/useFormModel";
import { xxxSettingsSchema } from "@/validation";

const props = defineProps<{ entityId: string }>();
const { t } = useI18n();
const { message } = useFeedback();
const project = useProjectScope();

// TODO: add the target entry to ProjScope and keep it aligned with backend AccessVO.
const manageCode = ProjScope.XxxManage;
const canEdit = () => project.can(manageCode);

const form = useFormModel<XxxSettingsForm>({
  defaultValues: () => ({ name: "", description: undefined }),
  schema: xxxSettingsSchema,
  draft: {
    featureKey: "project-xxx-settings",
    id: () => `project:xxx:${props.entityId}`,
    editable: canEdit,
  },
});
provide(LC_FORM_MODEL_KEY, form);

function toForm(vo: XxxSettingsVO): XxxSettingsForm {
  return {
    name: vo.name ?? "",
    description: vo.description ?? undefined,
  };
}

const settingsFetch = useFetch<XxxSettingsVO>(
  () => XxxApi.getSettings({ id: props.entityId }),
  {
    errorsToCaller: true,
    onSuccess: vo => form.reset(toForm(vo)),
  },
);
const settingsView = useFetchView(settingsFetch);

function load(): Promise<unknown> {
  return settingsFetch.run();
}
onMounted(() => void load());
watch(() => props.entityId, () => void load());

const action = useFormAction(form, {
  submit: values => XxxApi.updateSettings({ id: props.entityId, body: values }),
  onSuccess: () => {
    message({ kind: "success", message: t("feat.xxxSettings.feedback.updated.title") });
  },
});
const submitError = action.error;
</script>

<template>
  <WidgetState
    v-if="settingsView.loading.value"
    kind="loading"
  />
  <WidgetState
    v-else-if="settingsView.failed.value"
    :error="settingsFetch.error.value"
    :retry="settingsFetch.retry"
    kind="error"
  />

  <template v-else>
    <LcFormDraftRestoreBar :api="form.draft" />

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

    <LcFormErrorTip v-if="submitError" :error="submitError" />

    <ActionButton :can="manageCode" :action="action.submit" :icon="IconLucideSave" tone="brand">
      {{ t("base.action.save.label") }}
    </ActionButton>
  </template>
</template>
