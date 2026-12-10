<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import { missingContextError } from "@/shared/http/error";
import type { ProjectMemberPatchForm, ProjectRole, ProjectSpaceRole } from "@/api/schema";
import { NForm } from "naive-ui";
import { watch } from "vue";
import { useI18n } from "vue-i18n";
import IconLucideUserPlus from "~icons/lucide/user-plus";
import { ProjectMembersApi, ProjectSpaceMembersApi } from "@/api";
import { LC_FORM_MODEL_KEY, useFormModel } from "@/shared/form/useFormModel";
import { useFeedback } from "@/shared/composables/useFeedback";
import { useFormAction } from "@/shared/form/useFormAction";
import { ENUMS } from "@/components/meta/enums";
import LcFormDrawer from "@/shared/form/LcFormDrawer.vue";
import { requiredArray } from "@/validation";

const props = withDefaults(
  defineProps<{
    projectId?: number | null;
    spaceId?: number | null;
    defaultRoles?: ProjectRole[];
  }>(),
  { projectId: null, spaceId: null, defaultRoles: () => [] },
);
const emit = defineEmits<{ (e: "invited"): void }>();
const show = defineModel<boolean>("show", { required: true });
const { t } = useI18n();
const { message } = useFeedback();

function emptyMemberForm(): ProjectMemberPatchForm {
  return {
    accountIds: [],
    roles: [...(props.defaultRoles ?? [])],
  };
}

const form = useFormModel<ProjectMemberPatchForm>({
  defaultValues: emptyMemberForm,
  schema: {
    accountIds: [requiredArray("base.props.account")],
    roles: [requiredArray("base.props.role")],
  },
});
provide(LC_FORM_MODEL_KEY, form);

const action = useFormAction(form, {
  submit: async (f: ProjectMemberPatchForm) => {
    if (props.projectId != null) {
      await ProjectMembersApi.patchMembers({ projectId: props.projectId, body: f });
      return;
    }
    if (props.spaceId != null) {
      await ProjectSpaceMembersApi.patchMembers({
        spaceId: props.spaceId,
        body: { accountIds: f.accountIds, role: (f.roles[0] ?? "USER") as ProjectSpaceRole },
      });
      return;
    }
    throw missingContextError("member invite: missing projectId/spaceId");
  },
  onSuccess: () => {
    show.value = false;
    resetForm();
    emit("invited");
    message({ kind: "success", message: t("cmp.member.feedback.invited.message") });
  },
});

function resetForm(): void {
  form.reset();
}

watch(show, v => {
  if (!v) {
    resetForm();
  }
});
</script>

<template>
  <LcFormDrawer v-model:show="show" :error="action.error.value" :title="t('cmp.member.title.invite')" :width="520">
    <NForm label-placement="top" @submit.prevent="action.submit">
      <LcFormItem :label="t('base.props.account')" flex path="accountIds">
        <ActorTag
          v-for="id in form.accountIds"
          :id="id"
          :key="id"
          :badge="false"
          :size="24"
          closable
          kind="account"
          @close="form.accountIds = form.accountIds.filter(x => x !== id)"
        />
        <UserSelect v-model="form.accountIds" mode="user" multiple />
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
      <ActionButton :action="action.submit" :icon="IconLucideUserPlus" size="medium" tone="brand">
        {{ t("cmp.member.action.invite.label") }}
      </ActionButton>
    </template>
  </LcFormDrawer>
</template>
