<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { SelectOption } from "naive-ui";
import { NForm, NInput, NSelect, NSwitch } from "naive-ui";
import type { CiVariableScope, CiVariableUpsertForm, CiVariableVO, CiVarNamespaceBriefVO } from "@/api/schema";
import type { CiVariableRow } from "@/components/business/ciVariable";
import { computed, ref } from "vue";
import { useI18n } from "vue-i18n";
import IconLucideEye from "~icons/lucide/eye";
import IconLucideEyeOff from "~icons/lucide/eye-off";
import IconLucidePlus from "~icons/lucide/plus";
import IconLucideSave from "~icons/lucide/save";
import {
  AdminSystemCiVariablesApi,
  GitRepoCiVariablesApi,
  ProjectCiVariablesApi,
  ProjectCiVarNamespacesApi,
} from "@/api";
import { ENUMS } from "@/components/meta/enums";
import { NO_AUTOFILL_INPUT_PROPS } from "@/shared/form";
import { LC_FORM_MODEL_KEY, useFormModel } from "@/shared/form/useFormModel";
import { useFeedback } from "@/shared/composables/useFeedback";
import { useFormAction } from "@/shared/form/useFormAction";
import { ciVariableUpsertBody } from "@/domain/ci-variable";
import { ciVariableSchema } from "@/validation";

defineOptions({ name: "CiVariableDrawer" });

type FormValues = {
  [K in keyof CiVariableUpsertForm]-?: NonNullable<CiVariableUpsertForm[K]>;
};

const props = defineProps<{
  variable: CiVariableRow | null;
  scope: CiVariableScope;
  projectId?: number;
  repoId?: string;
}>();
const emit = defineEmits<{ (e: "saved"): void }>();
const show = defineModel<boolean>("show", { required: true });
const { message } = useFeedback();
const { t } = useI18n();

const isEdit = computed(() => !!props.variable);
const submitIcon = computed(() => (isEdit.value ? IconLucideSave : IconLucidePlus));
const submitLabel = computed(() => (isEdit.value ? t("base.action.save.label") : t("base.action.create.label")));

const form = useFormModel<FormValues>({
  defaultValues: () => ({
    key: "",
    rawValue: "",
    namespace: "",
    kind: "ENV",
    description: "",
    protected: false,
    masked: false,
    raw: false,
    hidden: false,
  }),
  schema: ciVariableSchema,
  draft: {
    featureKey: "ci-variable",
    id: () =>
      `${props.scope}:${props.scope === "SYSTEM" ? "system" : props.scope === "GIT_REPO" ? (props.repoId ?? "new") : (props.projectId ?? "new")}:${props.variable?.namespace ?? ""}:${props.variable?.key ?? "new"}`,
    sensitiveKeys: ["rawValue"],
  },
});
provide(LC_FORM_MODEL_KEY, form);

function toForm(row: CiVariableRow): FormValues {
  return {
    key: row.key ?? "",
    rawValue: row.rawValue ?? "",
    namespace: row.namespace ?? "",
    kind: row.kind ?? "ENV",
    description: row.description ?? "",
    protected: row.isProtected ?? false,
    masked: row.isMasked ?? false,
    raw: row.isRaw ?? false,
    hidden: row.isHidden ?? false,
  };
}

const namespaces = ref<CiVarNamespaceBriefVO[]>([]);
const namespaceOptions = computed<SelectOption[]>(() => {
  const opts: SelectOption[] = [{ label: t("cmp.ciVariable.props.namespace.optionAll"), value: "" }];
  for (const e of namespaces.value) {
    opts.push({ label: e.name, value: e.name });
  }
  return opts;
});

async function loadNamespaces() {
  const projectId = props.projectId;
  if (!projectId) {
    return;
  }
  namespaces.value = (await ProjectCiVarNamespacesApi.list({ projectId, body: { projectId } })) ?? [];
}

async function load() {
  revealed.value = false;
  if (props.variable) {
    action.reset(toForm(props.variable));
  } else {
    action.reset();
  }
  await loadNamespaces();
}

const action = useFormAction(form, {
  submit: (f: FormValues): Promise<CiVariableVO> => {
    const variable = props.variable;
    const body = ciVariableUpsertBody(f, variable);
    if (props.scope === "SYSTEM") {
      if (variable) {
        return AdminSystemCiVariablesApi.update({ key: variable.key, namespace: variable.namespace ?? "", body });
      }
      return AdminSystemCiVariablesApi.upsert({ body });
    }
    if (props.scope === "GIT_REPO") {
      if (!props.repoId) {
        throw new Error(t("cmp.ciVariable.feedback.errorNoGitRepo.title"));
      }
      if (variable) {
        return GitRepoCiVariablesApi.update({
          repoId: props.repoId,
          key: variable.key,
          namespace: variable.namespace ?? "",
          body,
        });
      }
      return GitRepoCiVariablesApi.upsert({ repoId: props.repoId, body });
    }
    if (!props.projectId) {
      throw new Error(t("cmp.ciVariable.feedback.errorProjectNotReady.title"));
    }
    if (variable) {
      return ProjectCiVariablesApi.update({
        projectId: props.projectId,
        key: variable.key,
        namespace: variable.namespace ?? "",
        body,
      });
    }
    return ProjectCiVariablesApi.upsert({ projectId: props.projectId, body });
  },
  onSuccess: () => {
    show.value = false;
    emit("saved");
    message({
      kind: "success",
      message: t(isEdit.value ? "cmp.ciVariable.feedback.updated.title" : "cmp.ciVariable.feedback.created.title"),
    });
  },
});

const title = computed(() =>
  isEdit.value
    ? t("cmp.ciVariable.title.edit", { key: props.variable?.key })
    : props.scope === "SYSTEM"
      ? t("cmp.ciVariable.title.system.new")
      : props.scope === "GIT_REPO"
        ? t("cmp.ciVariable.title.gitRepo.new")
        : t("cmp.ciVariable.title.project.new"),
);

const valuePlaceholder = computed(() => {
  if (isEdit.value && form.value.hidden) {
    return t("cmp.ciVariable.props.value.placeholder.hidden");
  }
  if (form.value.masked) {
    return isEdit.value
      ? t("cmp.ciVariable.props.value.placeholder.update")
      : t("cmp.ciVariable.props.value.placeholder.secret");
  }
  return t("cmp.ciVariable.props.value.placeholder.plaintext");
});
const valueDisabled = computed(() => isEdit.value && form.value.hidden);

const revealed = ref(false);
const displayValue = computed(() => {
  const raw = form.value.rawValue ?? "";
  if (form.value.masked && !revealed.value) {
    return raw
      .split("\n")
      .map(l => "•".repeat(l.length))
      .join("\n");
  }
  return raw;
});

function onValueInput(v: string) {
  form.value.rawValue = v;
}

const valueReadonly = computed(() => form.value.masked && !revealed.value);

const hosts = { form };
</script>

<template>
  <LcFormDrawer
    v-model:show="show"
    :error="action.error.value"
    :form="hosts.form"
    :load="load"
    :title="title"
    :width="600"
  >
    <NForm autocomplete="off" class="libci-form-sections" label-placement="top" @submit.prevent="action.submit">
      <section class="libci-form-section">
        <LcFormItem :label="t('cmp.ciVariable.props.key.label')" path="key">
          <NInput
            v-model:value="form.key"
            :disabled="isEdit"
            :placeholder="t('cmp.ciVariable.props.key.placeholder')"
          />
        </LcFormItem>

        <LcFormItem :label="t('cmp.ciVariable.props.namespace.label')" path="namespace">
          <NSelect
            :options="namespaceOptions"
            :placeholder="t('cmp.ciVariable.props.namespace.placeholder')"
            :value="form.namespace"
            clearable
            filterable
            @update:value="(v: string | number | null) => (form.namespace = v == null ? '' : String(v))"
          />
        </LcFormItem>

        <LcFormItem :label="t('cmp.ciVariable.props.kind.label')">
          <EnumRadio v-model="form.kind" :options="ENUMS.ciVariableKind" name="ciVariableKind" />
        </LcFormItem>

        <LcFormItem :label="t('cmp.ciVariable.props.value.label')">
          <div class="libci-variable-value">
            <NInput
              :autosize="{ minRows: 3, maxRows: 10 }"
              :disabled="valueDisabled"
              :input-props="NO_AUTOFILL_INPUT_PROPS"
              :placeholder="valuePlaceholder"
              :readonly="valueReadonly"
              :value="displayValue"
              style="width: 100%"
              type="textarea"
              @update:value="onValueInput"
            />
            <NButton
              v-if="form.masked && !valueDisabled"
              :aria-pressed="revealed"
              :title="
                revealed ? t('cmp.ciVariable.action.reveal.hide.label') : t('cmp.ciVariable.action.reveal.show.label')
              "
              class="libci-variable-value__reveal"
              quaternary
              @click="revealed = !revealed"
            >
              <IconLucideEye v-if="!revealed" />
              <IconLucideEyeOff v-else />
            </NButton>
          </div>
        </LcFormItem>

        <LcFormItem :label="t('cmp.ciVariable.props.description.label')" path="description">
          <NInput
            v-model:value="form.description"
            :autosize="{ minRows: 2, maxRows: 6 }"
            :placeholder="t('cmp.ciVariable.props.description.placeholder')"
            type="textarea"
          />
        </LcFormItem>
      </section>

      <section class="libci-form-section">
        <h3 class="libci-form-section__title">
          {{ t("cmp.ciVariable.title.security") }}
        </h3>
        <LcFormItem :show-label="false">
          <div class="libci-switch-row">
            <NSwitch v-model:value="form.protected" :round="false" />
            <span class="libci-switch-row__name">{{ t("cmp.ciVariable.props.protected.label") }}</span
            ><span class="libci-switch-row__hint">{{ t("cmp.ciVariable.props.protected.desc") }}</span>
          </div>
        </LcFormItem>
        <LcFormItem :show-label="false">
          <div class="libci-switch-row">
            <NSwitch v-model:value="form.masked" :round="false" />
            <span class="libci-switch-row__name">{{ t("cmp.ciVariable.props.masked.label") }}</span
            ><span class="libci-switch-row__hint">{{ t("cmp.ciVariable.props.masked.desc") }}</span>
          </div>
        </LcFormItem>
        <LcFormItem :show-label="false">
          <div class="libci-switch-row">
            <NSwitch v-model:value="form.raw" :round="false" />
            <span class="libci-switch-row__name">{{ t("cmp.ciVariable.props.raw.label") }}</span
            ><span class="libci-switch-row__hint">{{ t("cmp.ciVariable.props.raw.desc") }}</span>
          </div>
        </LcFormItem>
        <LcFormItem :show-label="false">
          <div class="libci-switch-row">
            <NSwitch v-model:value="form.hidden" :round="false" />
            <span class="libci-switch-row__name">{{ t("cmp.ciVariable.props.hidden.label") }}</span
            ><span class="libci-switch-row__hint">{{ t("cmp.ciVariable.props.hidden.desc") }}</span>
          </div>
        </LcFormItem>
      </section>
    </NForm>
    <template #footer>
      <ActionButton :action="action.submit" :icon="submitIcon" size="medium" tone="brand">
        {{ submitLabel }}
      </ActionButton>
    </template>
  </LcFormDrawer>
</template>

<style scoped>
.libci-variable-value {
  position: relative;
  width: 100%;
}

.libci-variable-value__reveal {
  position: absolute;
  top: 6px;
  right: 8px;
  z-index: 1;
  display: inline-flex;
  height: auto;
  padding: var(--space-2);
  border: none;
  background: transparent;
  cursor: pointer;
  color: var(--libci-color-text-tertiary);
}

.libci-variable-value__reveal:hover {
  color: var(--libci-color-text-primary);
}
</style>
