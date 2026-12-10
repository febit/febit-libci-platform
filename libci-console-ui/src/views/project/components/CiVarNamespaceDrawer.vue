<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { CiVarNamespaceBriefVO, CiVarNamespaceUpsertForm } from "@/api/schema";
import type { AccessDecision } from "@/domain/permission";
import { higherPermissionDecision } from "@/domain/permission";
import { NDatePicker, NForm, NInput, NSwitch } from "naive-ui";
import IconLucidePlus from "~icons/lucide/plus";
import IconLucideSave from "~icons/lucide/save";
import { ProjectCiVarNamespacesApi } from "@/api";
import { useProjectScope } from "@/composables";
import { LC_FORM_MODEL_KEY, useFormModel } from "@/shared/form/useFormModel";
import { useFeedback } from "@/shared/composables/useFeedback";
import { useFormAction } from "@/shared/form/useFormAction";
import { ENUMS } from "@/components/meta/enums";
import { ProjScope } from "@/domain/project-scopes";
import { projectNotLoadedError } from "@/shared/http/error";
import { requireValue } from "@/shared/utils/require";
import { toMillis } from "@/shared/utils/time";
import { MAX_DESC_LENGTH, maxLength, namespaceName, requiredText } from "@/validation";

defineOptions({ name: "CiVarNamespaceDrawer" });

const props = defineProps<{ namespace: CiVarNamespaceBriefVO | null }>();
const emit = defineEmits<{ (e: "saved"): void }>();
const show = defineModel<boolean>("show", { required: true });
const { message } = useFeedback();
const { t } = useI18n();
const project = useProjectScope();

function currentProjectId(): number {
  return requireValue(project.brief?.id, projectNotLoadedError());
}

const canManage = computed<AccessDecision>(() =>
  higherPermissionDecision(project.can(ProjScope.ManageSettings), t("base.action.higherPermission.tooltip")),
);

const editName = ref<string | null>(null);

const editTitle = computed(() =>
  editName.value == null
    ? t("feat.ciVarNamespaces.action.create.title")
    : `${t("feat.ciVarNamespaces.action.edit.title")} · ${editName.value || "—"}`,
);
const submitLabel = computed(() =>
  editName.value == null
    ? t("entity.ciVarNamespace.action.create.label")
    : t("entity.ciVarNamespace.action.save.label"),
);
const submitIcon = computed(() => (editName.value == null ? IconLucidePlus : IconLucideSave));

function emptyForm(): CiVarNamespaceUpsertForm {
  return {
    projectId: currentProjectId(),
    name: "",
    tier: "development",
    isProtected: false,
    requireApproval: false,
    autoStopAt: null,
    description: "",
  };
}

function toForm(row: CiVarNamespaceBriefVO): CiVarNamespaceUpsertForm {
  return {
    projectId: currentProjectId(),
    name: row.name,
    tier: row.tier || "development",
    isProtected: !!row.isProtected,
    requireApproval: !!row.requireApproval,
    autoStopAt: toMillis(row.autoStopAt) || null,
    description: row.description ?? "",
  };
}

const form = useFormModel<CiVarNamespaceUpsertForm>({
  defaultValues: emptyForm,
  schema: {
    name: [requiredText("entity.ciVarNamespace.props.name.label"), namespaceName()],
    description: [maxLength(MAX_DESC_LENGTH, "base.props.description")],
  },
  draft: {
    featureKey: "project-namespace",
    id: () => `${currentProjectId()}:${props.namespace?.name ?? "new"}`,
  },
});
provide(LC_FORM_MODEL_KEY, form);

const action = useFormAction(form, {
  submit: async (f: CiVarNamespaceUpsertForm) => {
    if (editName.value == null) {
      return ProjectCiVarNamespacesApi.create({ projectId: currentProjectId(), body: f });
    }
    return ProjectCiVarNamespacesApi.update({ projectId: currentProjectId(), name: editName.value, body: f });
  },
  onSuccess: () => {
    show.value = false;
    emit("saved");
    message({
      kind: "success",
      message:
        editName.value == null
          ? t("feat.ciVarNamespaces.feedback.created.title")
          : t("feat.ciVarNamespaces.feedback.updated.title"),
    });
  },
});

const upsertError = action.error;

function load() {
  const row = props.namespace;
  editName.value = row?.name ?? null;
  action.reset(row ? toForm(row) : undefined);
}

const hosts = { form };
</script>

<template>
  <LcFormDrawer
    v-model:show="show"
    :error="upsertError"
    :form="hosts.form"
    :load="load"
    :title="editTitle"
    :width="560"
  >
    <NForm class="libci-form-sections" @submit.prevent="action.submit">
      <section class="libci-form-section">
        <LcFormItem :label="t('entity.ciVarNamespace.props.name.label')" path="name">
          <NInput v-model:value="form.name" :placeholder="t('entity.ciVarNamespace.props.name.placeholder')" />
        </LcFormItem>
        <LcFormItem :label="t('base.props.description')" path="description">
          <NInput v-model:value="form.description" :autosize="{ minRows: 2, maxRows: 4 }" type="textarea" />
        </LcFormItem>
        <LcFormItem :label="t('base.props.tier')">
          <EnumRadio v-model="form.tier" :options="ENUMS.tier" />
        </LcFormItem>
        <LcFormItem :show-label="false">
          <div class="libci-switch-row">
            <NSwitch v-model:value="form.isProtected" :round="false" />
            <span class="libci-switch-row__name">{{ t("entity.ciVarNamespace.props.isProtected.label") }}</span
            ><span class="libci-switch-row__hint">{{ t("entity.ciVarNamespace.props.isProtected.hint") }}</span>
          </div>
        </LcFormItem>
        <LcFormItem :show-label="false">
          <div class="libci-switch-row">
            <NSwitch v-model:value="form.requireApproval" :round="false" />
            <span class="libci-switch-row__name">{{ t("entity.ciVarNamespace.props.requireApproval.label") }}</span
            ><span class="libci-switch-row__hint">{{ t("entity.ciVarNamespace.props.requireApproval.hint") }}</span>
          </div>
        </LcFormItem>
        <LcFormItem :label="t('base.props.autoStop')">
          <NDatePicker
            v-model:value="form.autoStopAt"
            :placeholder="t('entity.ciVarNamespace.props.autoStopAt.placeholder')"
            clearable
            style="width: 100%"
            type="datetime"
          />
        </LcFormItem>
      </section>
    </NForm>
    <template #footer>
      <ActionButton
        :access-decision="() => canManage"
        :action="action.submit"
        :icon="submitIcon"
        size="medium"
        tone="brand"
      >
        {{ submitLabel }}
      </ActionButton>
    </template>
  </LcFormDrawer>
</template>
