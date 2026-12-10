<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { GitRefVO, PipelineTriggerForm, PipelineVO } from "@/api/schema";
import type { AccessDecision, MemberCode } from "@/domain/permission";
import { higherPermissionDecision } from "@/domain/permission";
import type { FieldHints } from "@/shared/form/useFormModel";
import { LC_FORM_MODEL_KEY, useFormModel } from "@/shared/form/useFormModel";
import { NDynamicInput, NForm, NInput, NInputGroup, NInputGroupLabel } from "naive-ui";
import IconLucidePlay from "~icons/lucide/play";
import type { PipelineTriggerUiForm } from "@/api";
import { GitRepoCiSettingsApi, PipelinesApi } from "@/api";
import { useProjectScope } from "@/composables";
import { useFetch } from "@/shared/composables/useFetch";
import { useFormAction } from "@/shared/form/useFormAction";
import { SHORT_SHA_LENGTH } from "@/domain/git-commit";
import { refCommitShaOf } from "@/domain/git-ref";
import { ProjScope } from "@/domain/project-scopes";
import LcInlineError from "@/shared/components/ui/LcInlineError.vue";
import { gitRef, MAX_GIT_REF_LENGTH, maxLength, requiredValue } from "@/validation";

defineOptions({ name: "PipelineTriggerDrawer" });

const props = withDefaults(
  defineProps<{
    accessCode?: MemberCode;
    gitRepoId?: string;
    prefill?: { gitRepoId: string; ref: string; commitSha?: string; entry?: string; varNamespace?: string } | null;
  }>(),
  { accessCode: ProjScope.PipelineTrigger },
);
const emit = defineEmits<{ (e: "saved", pipeline: PipelineVO): void }>();
const show = defineModel<boolean>("show", { required: true });
const { t } = useI18n();
const project = useProjectScope();
const canTrigger = computed<AccessDecision>(() =>
  higherPermissionDecision(project.can(props.accessCode), t("base.action.higherPermission.tooltip")),
);

const repoLocked = computed(() => !!props.gitRepoId);

type Prefill = NonNullable<typeof props.prefill>;

const vars = ref<Array<{ name: string; value: string }>>([{ name: "", value: "" }]);

function variableIssue(): string | undefined {
  const names = new Set<string>();
  let duplicate = false;
  for (const v of vars.value) {
    const name = v.name.trim();
    if (!name) {
      if (v.value) {
        return t("validation.required.variableName");
      }
      continue;
    }
    if (names.has(name)) {
      duplicate = true;
    }
    names.add(name);
  }
  return duplicate ? t("validation.duplicate.variableName") : undefined;
}

// Selectors and the draft key stay string-based; only the submitted body carries the numeric repo id.
type TriggerDraft = Omit<PipelineTriggerForm, "gitRepoId"> & { gitRepoId: string };
const form = useFormModel<TriggerDraft>({
  defaultValues: () => ({
    gitRepoId: "",
    ref: "",
    commitSha: "",
    entry: "",
    varNamespace: "",
    variables: undefined,
  }),
  schema: {
    gitRepoId: [requiredValue(t("entity.pipeline.props.triggerGitRepo.label"))],
    ref: [
      requiredValue(t("entity.pipeline.props.ref.label")),
      gitRef(),
      maxLength(MAX_GIT_REF_LENGTH, "entity.pipeline.props.ref.label"),
    ],
  },
  constraints: [
    {
      validate: (): FieldHints => {
        const message = variableIssue();
        return message ? { variables: [{ severity: "error", message, source: "manual" }] } : {};
      },
    },
  ],
  draft: {
    featureKey: "project-pipeline-trigger",
    id: () => `${project.brief?.id ?? "new"}:${props.gitRepoId ?? props.prefill?.gitRepoId ?? "new"}`,
  },
});
provide(LC_FORM_MODEL_KEY, form);

watch(vars, () => form.validation.validateField("variables"), { deep: true });

function resetForm(prefill?: Prefill | null): void {
  // Must be one reset (prefill included): per-field assignment would flip the draft out of DETECTING.
  form.reset({
    gitRepoId: props.gitRepoId ?? prefill?.gitRepoId ?? "",
    ref: prefill?.ref ?? "",
    commitSha: prefill?.commitSha ?? "",
    entry: prefill?.entry ?? "",
    varNamespace: prefill?.varNamespace ?? "",
    variables: undefined,
  });
  vars.value = [{ name: "", value: "" }];
}

const action = useFormAction<TriggerDraft, PipelineTriggerUiForm, PipelineVO>(form, {
  submit: async (f: PipelineTriggerUiForm): Promise<PipelineVO> => PipelinesApi.trigger({ body: f }),
  build: (d: TriggerDraft): PipelineTriggerUiForm => ({
    gitRepoId: props.gitRepoId ?? d.gitRepoId,
    ref: d.ref.trim(),
    commitSha: d.commitSha?.trim() || undefined,
    entry: d.entry?.trim() || undefined,
    varNamespace: d.varNamespace?.trim() || undefined,
    variables: collectVars(),
  }),
  onSuccess: pipeline => {
    show.value = false;
    emit("saved", pipeline);
  },
});

function load() {
  resetForm(props.prefill);
  action.mutation.reset();
}

const defaultEntry = ref("");
const entryFetch = useFetch<string>(() => GitRepoCiSettingsApi.effectiveConfigPath({ repoId: form.value.gitRepoId }), {
  errorsToCaller: true,
  onSuccess: value => {
    defaultEntry.value = value ?? "";
  },
});
watch(
  () => form.value.gitRepoId,
  id => {
    defaultEntry.value = "";
    if (id) {
      void entryFetch.run();
    }
  },
);
const footerHint = computed(() => {
  const branch = form.value.ref.trim();
  if (!branch) {
    return undefined;
  }
  const sha = form.value.commitSha?.trim() ?? "";
  return sha
    ? t("entity.pipeline.hint.trigger", { ref: branch, sha: sha.slice(0, SHORT_SHA_LENGTH) })
    : t("entity.pipeline.hint.triggerLatest", { ref: branch });
});

const entryError = computed(() => entryFetch.error.value);
const entryPlaceholder = computed(() =>
  defaultEntry.value
    ? t("entity.pipeline.props.entry.placeholderDefault", { entry: defaultEntry.value })
    : t("entity.pipeline.props.entry.placeholder"),
);

// Clear ref and commitSha on repo switch, so the previous repo's commit never leaks into this trigger.
function onRepoUpdate(value: string | null): void {
  if (value !== form.value.gitRepoId) {
    form.value.ref = "";
    form.value.commitSha = "";
  }
  form.value.gitRepoId = value ?? "";
}

function onRefUpdate(value: string | null): void {
  form.value.ref = value ?? "";
}

function onRefSelect(option: GitRefVO | null): void {
  form.value.commitSha = refCommitShaOf(option) ?? "";
}

function onCreateVar() {
  return { name: "", value: "" };
}

function collectVars(): Record<string, string> | undefined {
  const result: Record<string, string> = {};
  for (const v of vars.value) {
    const name = v.name.trim();
    if (name) {
      result[name] = v.value;
    }
  }
  return Object.keys(result).length > 0 ? result : undefined;
}

const hosts = { form };
</script>

<template>
  <LcFormDrawer
    v-model:show="show"
    :error="action.error.value"
    :form="hosts.form"
    :hint="footerHint"
    :load="load"
    :title="t('entity.pipeline.action.trigger.label')"
    :width="520"
  >
    <NForm class="libci-form-sections" label-placement="top">
      <section class="libci-form-section">
        <LcFormItem :label="t('entity.pipeline.props.triggerGitRepo.label')" path="gitRepoId">
          <GitRepoSelect
            :disabled="repoLocked"
            :model-value="form.gitRepoId || null"
            @update:model-value="onRepoUpdate"
          />
        </LcFormItem>
        <LcFormItem :label="t('entity.pipeline.props.ref.label')" path="ref">
          <RefSelect
            :model-value="form.ref || null"
            :placeholder="t('entity.pipeline.props.ref.placeholder')"
            :repo-id="form.gitRepoId || null"
            @select="onRefSelect"
            @update:model-value="onRefUpdate"
          />
        </LcFormItem>
        <p v-if="form.commitSha" class="libci-form-hint libci-row" role="status">
          {{ t("entity.pipeline.props.commitSha.label") }}
          <CommitShaDisplay :sha="form.commitSha" />
        </p>
        <LcFormItem :label="t('entity.pipeline.props.entry.label')" path="entry">
          <NInput v-model:value="form.entry" :placeholder="entryPlaceholder" />
          <LcInlineError v-if="entryError" :error="entryError" :retry="() => void entryFetch.run()" />
        </LcFormItem>
        <LcFormItem :label="t('entity.pipeline.props.varNamespace.label')" flex path="varNamespace">
          <VarNamespaceSelect
            v-model="form.varNamespace"
            :leading-option="t('entity.pipeline.props.varNamespace.defaultOption')"
          />
        </LcFormItem>
        <LcFormItem :label="t('entity.pipeline.props.variables.label')" path="variables">
          <NDynamicInput v-model:value="vars" :on-create="onCreateVar">
            <template #default="{ value }">
              <NInputGroup>
                <NInput
                  v-model:value="value.name"
                  :placeholder="t('entity.pipeline.props.variables.name.placeholder')"
                  class="libci-row__grow"
                  @keydown.enter.prevent
                />
                <NInputGroupLabel class="libci-var-separator">=</NInputGroupLabel>
                <NInput
                  v-model:value="value.value"
                  :placeholder="t('entity.pipeline.props.variables.value.placeholder')"
                  class="libci-row__grow"
                  @keydown.enter.prevent
                />
              </NInputGroup>
            </template>
          </NDynamicInput>
        </LcFormItem>
      </section>
    </NForm>
    <template #footer>
      <ActionButton
        :access-decision="() => canTrigger"
        :action="action.submit"
        :icon="IconLucidePlay"
        size="medium"
        tone="teal"
      >
        {{ t("entity.pipeline.action.trigger.label") }}
      </ActionButton>
    </template>
  </LcFormDrawer>
</template>

<style scoped>
/* Naive writes its label theme vars inline; only !important can turn the filled cell into a plain separator. */
.libci-var-separator {
  --n-group-label-color: transparent !important;
  --n-group-label-border: none !important;
  --n-group-label-text-color: var(--libci-color-text-tertiary) !important;

  padding-inline: var(--space-sm);
}
</style>
