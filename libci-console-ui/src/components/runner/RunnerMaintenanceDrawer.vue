<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { RunnerMaintenanceForm, RunnerScope, RunnerVO } from "@/api/schema";
import { NForm, NInput, NSwitch } from "naive-ui";
import { useI18n } from "vue-i18n";
import IconLucideSave from "~icons/lucide/save";
import { AdminSystemRunnersApi, GitRepoRunnersApi, ProjectRunnersApi } from "@/api";
import { LC_FORM_MODEL_KEY, useFormModel } from "@/shared/form/useFormModel";
import { useFeedback } from "@/shared/composables/useFeedback";
import { useFormAction } from "@/shared/form/useFormAction";
import { requireValue } from "@/shared/utils/require";
import { MAX_RUNNER_DESC_LENGTH, maxLength, requiredText } from "@/validation";

defineOptions({ name: "RunnerMaintenanceDrawer" });

const props = defineProps<{
  runner: RunnerVO | null;
  scope: RunnerScope;
  projectId?: number;
  repoId?: string;
}>();
const emit = defineEmits<{ (e: "saved"): void }>();
const show = defineModel<boolean>("show", { required: true });
const { message } = useFeedback();
const { t } = useI18n();

const form = useFormModel<RunnerMaintenanceForm>({
  defaultValues: () => ({
    enabled: true,
    locked: false,
    maintenanceNote: "",
  }),
  schema: {
    maintenanceNote: [
      requiredText("entity.runner.props.labelMaintenanceNote.label"),
      maxLength(MAX_RUNNER_DESC_LENGTH, "entity.runner.props.labelMaintenanceNote.label"),
    ],
  },
  draft: {
    featureKey: "runner",
    id: () => `${props.runner?.id ?? "new"}:maintenance`,
  },
});
provide(LC_FORM_MODEL_KEY, form);

function requireProjectId(): number {
  return requireValue(props.projectId, t("entity.runner.feedback.missingProjectId.message"));
}

function requireRepoId(): string {
  return requireValue(props.repoId, t("entity.runner.feedback.missingGitRepoId.message"));
}

function load() {
  if (!props.runner) {
    return;
  }
  action.reset({
    enabled: props.runner.enabled ?? true,
    locked: props.runner.locked ?? false,
    maintenanceNote: props.runner.maintenanceNote ?? "",
  });
}

const action = useFormAction(form, {
  submit: async (payload: RunnerMaintenanceForm) => {
    const id = props.runner?.id;
    if (id == null) {
      throw new Error(t("entity.runner.feedback.missingId.message"));
    }
    const body: RunnerMaintenanceForm = {
      enabled: payload.enabled,
      locked: payload.locked,
      maintenanceNote: payload.maintenanceNote,
    };
    if (props.scope === "PROJECT") {
      await ProjectRunnersApi.updateMaintenance({ projectId: requireProjectId(), id, body });
      return;
    }
    if (props.scope === "GIT_REPO") {
      await GitRepoRunnersApi.updateMaintenance({ repoId: requireRepoId(), id, body });
      return;
    }
    await AdminSystemRunnersApi.updateMaintenance({ id, body });
  },
  onSuccess: () => {
    show.value = false;
    emit("saved");
    message({ kind: "success", message: t("entity.runner.feedback.updated.title") });
  },
});
const hosts = { form };
</script>

<template>
  <LcFormDrawer
    v-model:show="show"
    :error="action.error.value"
    :form="hosts.form"
    :load="load"
    :title="t('entity.runner.action.maintenance.title')"
    :width="520"
  >
    <NForm class="libci-form-sections" label-placement="top" @submit.prevent="action.submit">
      <section class="libci-form-section">
        <LcFormItem :label="t('entity.runner.props.labelEnabled.label')">
          <div class="libci-switch-row">
            <NSwitch v-model:value="form.enabled" :round="false" />
            <span class="libci-switch-row__hint">{{ t("entity.runner.status.enabled.hint") }}</span>
          </div>
        </LcFormItem>
        <LcFormItem :label="t('entity.runner.props.labelLocked.label')">
          <div class="libci-switch-row">
            <NSwitch v-model:value="form.locked" :round="false" />
            <span class="libci-switch-row__hint">{{ t("entity.runner.props.lockedHintSystem.hint") }}</span>
          </div>
        </LcFormItem>
        <LcFormItem :label="t('entity.runner.props.labelMaintenanceNote.label')" path="maintenanceNote">
          <NInput
            v-model:value="form.maintenanceNote"
            :autosize="{ minRows: 2, maxRows: 4 }"
            :placeholder="t('entity.runner.props.maintenanceNote.placeholder')"
            type="textarea"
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
