<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import { missingContextError } from "@/shared/http/error";
import type { ProjectMemberUpdateForm, ProjectMemberVO, ProjectRole } from "@/api/schema";
import { NForm } from "naive-ui";
import { provide, watch } from "vue";
import { useI18n } from "vue-i18n";
import IconLucideSave from "~icons/lucide/save";
import { ProjectMembersApi } from "@/api";
import { useProjectScope } from "@/composables";
import { LC_FORM_MODEL_KEY, useFormModel } from "@/shared/form/useFormModel";
import { useFormAction } from "@/shared/form/useFormAction";
import { ENUMS } from "@/components/meta/enums";
import LcFormDrawer from "@/shared/form/LcFormDrawer.vue";
import { requiredArray } from "@/validation";

const props = withDefaults(
  defineProps<{
    member?: ProjectMemberVO | null;
  }>(),
  { member: null },
);
const emit = defineEmits<{ (e: "saved"): void }>();
const show = defineModel<boolean>("show", { required: true });
const project = useProjectScope();
const { t } = useI18n();

function emptyForm(): ProjectMemberUpdateForm {
  return { roles: [], exactly: true };
}

const form = useFormModel<ProjectMemberUpdateForm>({
  defaultValues: emptyForm,
  schema: {
    roles: [requiredArray("base.props.role")],
  },
});
provide(LC_FORM_MODEL_KEY, form);

function load(): void {
  action.reset({ roles: [...(props.member?.roles ?? [])] as ProjectRole[], exactly: true });
}

const action = useFormAction(form, {
  submit: async (f: ProjectMemberUpdateForm) => {
    const member = props.member;
    const projectId = project.brief?.id;
    if (member == null || member.accountId == null || projectId == null) {
      throw missingContextError("member edit: missing projectId/member");
    }
    // exactly: the backend replaces the whole role set, never a delta.
    await ProjectMembersApi.update({
      projectId,
      accountId: member.accountId,
      body: { roles: f.roles, exactly: true },
    });
  },
  onSuccess: () => {
    show.value = false;
    emit("saved");
  },
});

watch(show, v => {
  if (!v) {
    action.reset(emptyForm());
  }
});

const hosts = { form };
</script>

<template>
  <LcFormDrawer
    v-model:show="show"
    :error="action.error.value"
    :form="hosts.form"
    :load="load"
    :title="t('cmp.member.title.edit')"
    :width="480"
  >
    <NForm label-placement="top" @submit.prevent="action.submit">
      <LcFormItem :label="t('base.props.account')">
        <ActorTag v-if="member" :id="member.accountId ?? null" :badge="false" :size="24" kind="account" />
      </LcFormItem>
      <LcFormItem :label="t('base.props.role')" path="roles">
        <EnumSelect
          v-model="form.roles"
          :options="ENUMS.projectRole"
          :placeholder="t('cmp.member.props.roles.placeholder')"
          multiple
        />
      </LcFormItem>
    </NForm>
    <template #footer>
      <ActionButton :action="action.submit" :icon="IconLucideSave" size="medium" tone="brand">
        {{ t("base.action.save.label") }}
      </ActionButton>
    </template>
  </LcFormDrawer>
</template>
