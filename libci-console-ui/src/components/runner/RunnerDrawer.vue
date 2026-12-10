<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import { missingContextError } from "@/shared/http/error";
import { requireValue } from "@/shared/utils/require";
import type { RunnerBasicUpdateForm, RunnerBasicVO, RunnerCreateForm, RunnerScope, RunnerVO } from "@/api/schema";
import type { FormSchema } from "@/validation";
import { runnerBasicSchema, runnerCreateSchema } from "@/validation";
import { NDynamicTags, NForm, NInput, NInputNumber, NSwitch } from "naive-ui";
import { useI18n } from "vue-i18n";
import IconLucidePlus from "~icons/lucide/plus";
import IconLucideSave from "~icons/lucide/save";
import { AdminSystemRunnersApi, GitRepoRunnersApi, ProjectRunnersApi } from "@/api";
import { LC_FORM_MODEL_KEY, useFormModel } from "@/shared/form/useFormModel";
import { useFeedback } from "@/shared/composables/useFeedback";
import { useFormAction } from "@/shared/form/useFormAction";
import { ENUMS } from "@/components/meta/enums";
import { runnerLockedHint } from "@/components/meta/runner";

defineOptions({ name: "RunnerDrawer" });

const props = defineProps<{
  scope: RunnerScope;
  runner?: RunnerVO | null;
  projectId?: number;
  repoId?: string;
}>();

const emit = defineEmits<{ (e: "saved"): void; (e: "token-generated", runner: RunnerVO): void }>();
const show = defineModel<boolean>("show", { required: true });
const { message } = useFeedback();
const { t } = useI18n();

const isEdit = computed(() => !!props.runner);

function requireProjectId(): number {
  return requireValue(props.projectId, t("entity.runner.feedback.missingProjectId.message"));
}

function requireRepoId(): string {
  return requireValue(props.repoId, t("entity.runner.feedback.missingGitRepoId.message"));
}

function emptyForm(): RunnerCreateForm {
  return {
    name: "",
    accessLevel: "not_protected",
    locked: false,
    runUntagged: true,
    enabled: true,
    timeoutMaxSec: undefined,
    tags: [],
    description: "",
    maintenanceNote: "",
  };
}

function toForm(row: RunnerVO): RunnerCreateForm {
  return {
    name: row.name ?? "",
    accessLevel: row.accessLevel ?? "not_protected",
    locked: row.locked ?? false,
    runUntagged: row.runUntagged ?? false,
    enabled: row.enabled ?? true,
    timeoutMaxSec: row.timeoutMaxSec,
    tags: [...(row.tags ?? [])],
    description: row.description ?? "",
    maintenanceNote: row.maintenanceNote ?? "",
  };
}

const runnerSchema = computed<FormSchema>(() => (isEdit.value ? runnerBasicSchema : runnerCreateSchema));

const form = useFormModel<RunnerCreateForm>({
  defaultValues: emptyForm,
  schema: runnerSchema,
  draft: {
    featureKey: "runner",
    // The scope must be part of the draft id, or "new" shares one slot across the 3 scopes.
    id: () => `${props.scope}:${props.runner?.id ?? "new"}`,
  },
});
provide(LC_FORM_MODEL_KEY, form);

type RunnerPayload = RunnerCreateForm | RunnerBasicUpdateForm;

const action = useFormAction<RunnerCreateForm, RunnerPayload, RunnerVO | RunnerBasicVO>(form, {
  build: (f): RunnerPayload => {
    const base: RunnerBasicUpdateForm = {
      name: f.name,
      accessLevel: f.accessLevel,
      runUntagged: f.runUntagged,
      timeoutMaxSec: f.timeoutMaxSec,
      description: f.description,
      tags: f.tags,
    };
    return isEdit.value ? base : { ...base, locked: f.locked, enabled: f.enabled, maintenanceNote: f.maintenanceNote };
  },
  submit: (body: RunnerPayload) => {
    if (isEdit.value) {
      const id = props.runner?.id;
      if (id == null) {
        throw missingContextError("runner drawer: missing runner id");
      }
      if (props.scope === "PROJECT") {
        return ProjectRunnersApi.updateBasic({ projectId: requireProjectId(), id, body });
      }
      if (props.scope === "GIT_REPO") {
        return GitRepoRunnersApi.updateBasic({ repoId: requireRepoId(), id, body });
      }
      return AdminSystemRunnersApi.updateBasic({ id, body });
    }
    const createBody = body as RunnerCreateForm;
    if (props.scope === "PROJECT") {
      return ProjectRunnersApi.create({ projectId: requireProjectId(), body: createBody });
    }
    if (props.scope === "GIT_REPO") {
      return GitRepoRunnersApi.create({ repoId: requireRepoId(), body: createBody });
    }
    return AdminSystemRunnersApi.create({ body: { ...createBody } });
  },
  onSuccess: data => {
    if (isEdit.value) {
      message({ kind: "success", message: t("entity.runner.feedback.updated.title") });
    } else {
      message({ kind: "success", message: t("entity.runner.feedback.created.title") });
      if ("scope" in data && data.id != null) {
        emit("token-generated", data);
      }
    }
    show.value = false;
    emit("saved");
  },
});

function load() {
  const row = props.runner;
  action.reset(row ? toForm(row) : undefined);
}

const lockedHint = computed(() => runnerLockedHint(props.scope));
const title = computed(() =>
  isEdit.value ? t("entity.runner.action.edit.title") : t("entity.runner.action.create.title"),
);
const footerIcon = computed(() => (isEdit.value ? IconLucideSave : IconLucidePlus));
const footerLabel = computed(() =>
  isEdit.value ? t("base.action.save.label") : t("entity.runner.props.footerRegister.label"),
);
const hosts = { form };
</script>

<template>
  <LcFormDrawer
    v-model:show="show"
    :error="action.error.value"
    :form="hosts.form"
    :load="load"
    :title="title"
    :width="520"
  >
    <NForm class="libci-form-sections" label-placement="top" @submit.prevent="action.submit">
      <section class="libci-form-section">
        <LcFormItem :label="t('base.props.name')" path="name">
          <NInput v-model:value="form.name" :placeholder="t('entity.runner.props.name.placeholder')" />
        </LcFormItem>
        <LcFormItem :label="t('entity.runner.props.labelDescription.label')" path="description">
          <NInput
            v-model:value="form.description"
            :autosize="{ minRows: 2, maxRows: 4 }"
            :placeholder="t('entity.runner.props.description.placeholder')"
            type="textarea"
          />
        </LcFormItem>
        <LcFormItem :label="t('entity.runner.props.labelAccessLevel.label')">
          <EnumSelect v-model="form.accessLevel" :options="ENUMS.runnerAccessLevel" />
        </LcFormItem>
        <LcFormItem :label="t('entity.runner.props.labelRunUntagged.label')">
          <div class="libci-switch-row">
            <NSwitch v-model:value="form.runUntagged" :round="false" />
            <span class="libci-switch-row__hint">
              <template v-if="form.accessLevel === 'ref_protected'">{{
                t("entity.runner.props.runUntaggedProtected.hint")
              }}</template>
              <template v-else>{{ t("entity.runner.props.runUntaggedHint.hint") }}</template>
            </span>
          </div>
        </LcFormItem>
        <LcFormItem :label="t('base.props.tags')" path="tags">
          <NDynamicTags v-model:value="form.tags" />
        </LcFormItem>
        <LcFormItem :label="t('entity.runner.props.labelTimeout.label')">
          <NInputNumber
            v-model:value="form.timeoutMaxSec"
            :keyboard="{ ArrowUp: false, ArrowDown: false }"
            :min="0"
            :placeholder="t('entity.runner.props.timeout.placeholder')"
            :show-button="false"
            style="width: 100%"
          />
        </LcFormItem>
        <LcFormItem v-if="!isEdit" :label="t('entity.runner.props.labelEnabled.label')">
          <div class="libci-switch-row">
            <NSwitch v-model:value="form.enabled" :round="false" />
            <span class="libci-switch-row__hint">{{ t("entity.runner.status.enabled.hint") }}</span>
          </div>
        </LcFormItem>
        <LcFormItem v-if="!isEdit" :label="t('entity.runner.props.labelLocked.label')">
          <div class="libci-switch-row">
            <NSwitch v-model:value="form.locked" :round="false" />
            <span class="libci-switch-row__hint">{{ lockedHint }}</span>
          </div>
        </LcFormItem>
        <LcFormItem v-if="!isEdit" :label="t('entity.runner.props.labelMaintenanceNote.label')" path="maintenanceNote">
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
      <ActionButton :action="action.submit" :icon="footerIcon" size="medium" tone="brand">
        {{ footerLabel }}
      </ActionButton>
    </template>
  </LcFormDrawer>
</template>
