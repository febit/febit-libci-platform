<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { GitInstanceAdminVO, GitInstanceCreateForm, GitInstanceKind } from "@/api/schema";
import { NForm, NInput, NSwitch } from "naive-ui";
import IconLucidePlug from "~icons/lucide/plug";
import { AdminGitInstancesApi } from "@/api";
import { LC_FORM_MODEL_KEY, useFormModel } from "@/shared/form/useFormModel";
import { useFeedback } from "@/shared/composables/useFeedback";
import { useFormAction } from "@/shared/form/useFormAction";
import { ENUMS } from "@/components/meta/enums";
import { gitInstanceCreateSchema, slugify } from "@/validation";

defineOptions({ name: "AdminGitInstanceCreateDrawer" });

const emit = defineEmits<{ (e: "created", instance: GitInstanceAdminVO): void }>();
const show = defineModel<boolean>("show", { required: true });
const { message } = useFeedback();
const { t } = useI18n();

interface CreateForm {
  slug: string;
  kind: GitInstanceKind | "";
  name: string;
  description: string | null;
  enabled: boolean;
}

function emptyForm(): CreateForm {
  return {
    slug: "",
    kind: "",
    name: "",
    description: null,
    enabled: true,
  };
}

const form = useFormModel<CreateForm>({
  defaultValues: emptyForm,
  schema: gitInstanceCreateSchema,
  draft: {
    featureKey: "admin-git-instance",
    id: () => "git-instance:new",
  },
});
provide(LC_FORM_MODEL_KEY, form);
const effectiveSlug = computed(() => form.value.slug || slugify(form.value.name));

function load() {
  form.reset();
}

const action = useFormAction<CreateForm, GitInstanceCreateForm, GitInstanceAdminVO>(form, {
  build: f => ({
    ...f,
    slug: effectiveSlug.value,
    description: f.description ?? undefined,
    kind: f.kind as GitInstanceKind,
    quickLinkEnabled: false,
  }),
  extraValidate: f => (!effectiveSlug.value && f.name.trim() ? { slug: t("validation.derivedSlug") } : {}),
  submit: body => AdminGitInstancesApi.create({ body }),
  onSuccess: instance => {
    show.value = false;
    emit("created", instance);
    message({
      kind: "success",
      message: t("feat.gitInstanceCreate.feedback.connected.title"),
    });
  },
});

const title = computed(() => t("feat.gitInstanceCreate.title"));
const submitError = action.error;
const hosts = { form };
</script>

<template>
  <LcFormDrawer v-model:show="show" :error="submitError" :form="hosts.form" :load="load" :title="title" :width="560">
    <NForm class="libci-form-sections" label-placement="top" @submit.prevent="action.submit">
      <section class="libci-form-section">
        <LcFormItem :label="t('entity.gitInstance.props.kind.label')" path="kind">
          <EnumSelect
            v-model="form.kind"
            :options="ENUMS.gitInstanceKind"
            :placeholder="t('entity.gitInstance.props.kind.placeholder')"
          />
        </LcFormItem>
        <LcFormItem :label="t('base.props.name')" path="name">
          <NInput v-model:value="form.name" :placeholder="t('entity.gitInstance.props.name.placeholder')" />
        </LcFormItem>
        <LcFormItem :label="t('base.props.slug')" flex path="slug">
          <NInput
            v-model:value="form.slug"
            :placeholder="
              effectiveSlug
                ? t('entity.gitInstance.props.slug.autoGen.label', { slug: effectiveSlug })
                : t('entity.gitInstance.props.slug.placeholder')
            "
          />
        </LcFormItem>
        <LcFormItem :label="t('base.props.description')" path="description">
          <NInput v-model:value="form.description" :autosize="{ minRows: 2, maxRows: 4 }" type="textarea" />
        </LcFormItem>
        <LcFormItem :label="t('base.status.enabled')">
          <NSwitch v-model:value="form.enabled" :round="false" />
        </LcFormItem>
      </section>
    </NForm>

    <template #footer>
      <ActionButton :action="action.submit" :icon="IconLucidePlug" size="medium" tone="brand">
        {{ t("base.action.connect.label") }}
      </ActionButton>
    </template>
  </LcFormDrawer>
</template>
