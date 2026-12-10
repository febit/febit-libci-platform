<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { SectionNavItem } from "@/shared/components/ui/sectionNav";
import type { CiOption, CiSettingsVO } from "@/api/schema";
import type { AccessDecision } from "@/domain/permission";
import { dirtySaveDecision, higherPermissionDecision } from "@/domain/permission";
import type { BoolKey, CiFormState } from "./ciSettingsFields";
import {
  BOOL_BINDING,
  BOOL_KEYS,
  CI_DEFAULTS,
  clearedDefaults,
  defaultProtectedRefs,
  FIELD_OF_KEY,
  isSameSubmission,
  parseOrNull,
  parseProtectedRefs,
  parseServerValue,
} from "./ciSettingsFields";
import { NForm, NInput, NInputNumber, NSwitch } from "naive-ui";
import { computed, onMounted, ref, withDefaults } from "vue";
import IconLucideClock from "~icons/lucide/clock";
import IconLucideFileCode from "~icons/lucide/file-code";
import IconLucideSave from "~icons/lucide/save";
import IconLucideShield from "~icons/lucide/shield";
import IconLucideTrash2 from "~icons/lucide/trash2";
import IconLucideZap from "~icons/lucide/zap";
import { GitRepoCiSettingsApi } from "@/api";
import RefRuleHint from "@/components/business/RefRuleHint.vue";
import { useProjectScope, useSectionScrollSpy } from "@/composables";
import { useFeedback } from "@/shared/composables/useFeedback";
import { useFetch } from "@/shared/composables/useFetch";
import { useFormModel } from "@/shared/form/useFormModel";
import { useMutation } from "@/shared/composables/useMutation";
import { protectedRefPatternProblem } from "@/domain/protected-ref";
import { ProjScope } from "@/domain/project-scopes";
import { canSaveOnEnter } from "@/shared/form";

const props = withDefaults(defineProps<{ repoId: string; readonly?: boolean }>(), { readonly: false });

const { t } = useI18n();
const project = useProjectScope();
const feedback = useFeedback();

const canEdit = computed<AccessDecision>(() =>
  props.readonly
    ? t("feat.projectGitRepoHome.archivedReadonly")
    : higherPermissionDecision(project.can(ProjScope.GitRepoEditCiSettings), t("base.action.higherPermission.tooltip")),
);
// Must compare strictly to true: canEdit's string form means "denied + reason", negation would allow it.
const canWrite = computed(() => canEdit.value === true);

const list = ref<CiSettingsVO[]>([]);
const fetch = useFetch(() => GitRepoCiSettingsApi.list({ repoId: props.repoId, body: {} }), {
  errorsToCaller: true,
  onSuccess: rows => {
    list.value = rows;
    // keepDirty must stay: an error-state retry runs onSuccess again, unsaved edits must survive it.
    form.reset(
      {
        configPath: (findValue("REPO_CONFIG_PATH") as string) ?? "",
        defaultBranch: (findValue("REPO_DEFAULT_BRANCH") as string) ?? "",
        gitDepth: parseOrNull(findValue("REPO_GIT_DEPTH")),
        protectedRefs: parseProtectedRefs(findValue("REPO_PROTECTED_REFS")),
        sharedEnabled: findBool("RUNNERS_SHARED_ENABLED"),
        autoCancel: findBool("WORKFLOW_AUTO_CANCEL"),
        buildTimeout: parseOrNull(findValue("WORKFLOW_BUILD_TIMEOUT")),
        keepLatestArtifact: findBool("STORAGE_KEEP_LATEST_ARTIFACT"),
        autoDevops: findBool("FEATURE_AUTO_DEVOPS"),
      },
      { keepDirty: true },
    );
  },
});

const map = computed<Record<string, unknown>>(() => {
  const m: Record<string, unknown> = {};
  for (const s of list.value) {
    m[s.key ?? ""] = s.value;
  }
  return m;
});

const form = useFormModel<CiFormState>({
  defaultValues: () => ({
    configPath: "",
    defaultBranch: "",
    gitDepth: null,
    protectedRefs: defaultProtectedRefs(),
    // Must fall back to platform defaults: before a load (or after a failed one) switches still show them.
    sharedEnabled: BOOL_BINDING.RUNNERS_SHARED_ENABLED.fallback,
    autoCancel: BOOL_BINDING.WORKFLOW_AUTO_CANCEL.fallback,
    buildTimeout: null,
    keepLatestArtifact: BOOL_BINDING.STORAGE_KEEP_LATEST_ARTIFACT.fallback,
    autoDevops: BOOL_BINDING.FEATURE_AUTO_DEVOPS.fallback,
  }),
  draft: {
    featureKey: "project-ci",
    id: () => props.repoId,
    editable: () => canEdit.value === true,
  },
  highlightChanged: true,
});

// The draft is a whole-form snapshot while each field saves separately: it must survive while any field is unsaved.

const upsertMutation = useMutation<{ key: CiOption; value: unknown }, CiSettingsVO>(
  async f => GitRepoCiSettingsApi.upsert({ repoId: props.repoId, key: f.key, body: { value: f.value } }),
  {
    onSuccess: (data, vars) => {
      // Never touch the list without a key: neither the entry nor the form field could be located.
      if (data.key != null) {
        const idx = list.value.findIndex(s => s.key === data.key);
        if (idx >= 0) {
          list.value[idx] = data;
        } else {
          list.value.push(data);
        }
        // The backend rewrites empty values to defaults: fill back the server value, not the submitted one.
        applySavedValue(data.key, data.value, vars.value);
      }
      // Clear the draft only when nothing else is unsaved.
      if (!form.dirty) {
        form.draft?.commit();
      }
    },
  },
);

const boolTags = Object.fromEntries(BOOL_KEYS.map(k => [k, upsertMutation.withTag(k)])) as Record<
  BoolKey,
  ReturnType<typeof upsertMutation.withTag>
>;

function boolLoading(key: BoolKey) {
  return boolTags[key].loading.value;
}

function hasValue(key: string) {
  return map.value[key] !== undefined && map.value[key] !== null;
}

function findValue(key: CiOption): unknown {
  return list.value.find((s: CiSettingsVO) => s.key === key)?.value;
}

function findBool(key: BoolKey): boolean {
  return parseServerValue(key, findValue(key)) as boolean;
}

async function load() {
  upsertMutation.reset();
  for (const t of Object.values(boolTags)) {
    t.reset();
  }
  await fetch.run();
}

async function saveCiText(key: CiOption, value: string | number | null): Promise<boolean> {
  const normalized = value === "" ? null : value;
  return (await upsertMutation.run({ key, value: normalized })).ok;
}

async function saveCiBool(key: BoolKey, value: boolean): Promise<boolean> {
  if ((await boolTags[key].run({ key, value })).ok) {
    return true;
  }
  // Failure: the switch already flipped optimistically, so roll back to the current server value.
  const binding = BOOL_BINDING[key];
  form.value[binding.field] = findBool(key);
  return false;
}

// Only this field is marked clean; other fields stay dirty.
function applySavedValue(key: CiOption, savedValue: unknown, submittedValue: unknown): void {
  const field = FIELD_OF_KEY[key];
  // The field changed in flight: keep the new (unsaved) input.
  if (!isSameSubmission(key, form.value[field], submittedValue)) {
    return;
  }
  Object.assign(form.value, { [field]: parseServerValue(key, savedValue) });
  form.markFieldClean(field);
}

const removeMutation = useMutation<{ key: CiOption; submitted: unknown }, void>(
  async ({ key }) => {
    await GitRepoCiSettingsApi.remove({ repoId: props.repoId, key });
  },
  {
    onSuccess: (_data, { key, submitted }) => {
      feedback.message({ kind: "success", message: t("feat.projectCiSettings.feedback.removed.title") });
      list.value = list.value.filter(s => s.key !== key);
      const cleared = clearedDefaults(key);
      if (cleared == null || !isSameSubmission(key, form.value[FIELD_OF_KEY[key]], submitted)) {
        return;
      }
      Object.assign(form.value, cleared);
      // Must advance the baseline, or the delete is recorded as an unsaved edit and offers a draft.
      form.markFieldClean(FIELD_OF_KEY[key]);
    },
  },
);

async function removeCiSetting(key: CiOption): Promise<boolean> {
  return (await removeMutation.run({ key, submitted: form.value[FIELD_OF_KEY[key]] })).ok;
}

async function saveProtectedRefs(): Promise<boolean> {
  const valid = form.value.protectedRefs.filter(r => r.pattern.trim());
  // The backend stores the pattern verbatim and rejects an edge space: fail here instead of round-tripping a 400.
  if (valid.some(r => protectedRefPatternProblem(r) !== null)) {
    feedback.message({ kind: "warning", message: t("validation.protectedRef.edgeSpace") });
    return false;
  }
  const saved = await upsertMutation.run({
    key: "REPO_PROTECTED_REFS",
    value: valid.length > 0 ? valid : null,
  });
  return saved.ok;
}

// form is unwrapped in templates: the draft handle must go through a computed.
const draftApi = computed(() => form.draft);

function isFieldDirty(field: keyof CiFormState): boolean {
  return form.dirtyFields.has(field);
}

function fieldSaveDecision(field: keyof CiFormState): AccessDecision {
  return dirtySaveDecision(canEdit.value, isFieldDirty(field), t("base.action.save.tooltip"));
}

function saveOnEnter(
  event: KeyboardEvent,
  key: CiOption,
  value: string | number | null,
  field: keyof CiFormState,
): void {
  const allowed = canSaveOnEnter(event, {
    canWrite: canWrite.value,
    dirty: isFieldDirty(field),
    saving: upsertMutation.loading.value,
  });
  if (allowed) {
    void saveCiText(key, value);
  }
}

onMounted(load);

const SECTION_KEYS = ["pathDepth", "protectedRefs", "autoStrategy", "timeoutKeep"] as const;
type SectionKey = (typeof SECTION_KEYS)[number];
const sections = computed<SectionNavItem<SectionKey>[]>(() => [
  { key: "pathDepth", label: t("feat.projectCiSettings.section.pathDepth"), icon: IconLucideFileCode },
  { key: "protectedRefs", label: t("feat.projectCiSettings.section.protectedRefs"), icon: IconLucideShield },
  { key: "autoStrategy", label: t("feat.projectCiSettings.section.autoStrategy"), icon: IconLucideZap },
  { key: "timeoutKeep", label: t("feat.projectCiSettings.section.timeoutKeep"), icon: IconLucideClock },
]);

const panelRef = ref<HTMLElement | null>(null);
const { activeSection, scrollToSection } = useSectionScrollSpy(SECTION_KEYS, { scrollContainer: panelRef });
</script>

<template>
  <div ref="panelRef" class="repo-home__ci-settings libci-generic-settings libci-generic-settings--loose">
    <LcSectionLayout
      :active="activeSection"
      :items="sections"
      :nav-label="t('feat.nav.ciSettings')"
      gap
      @select="scrollToSection"
    >
      <LcFormDraftRestoreBar v-if="draftApi" :api="draftApi" />

      <WidgetState v-if="fetch.loading.value && list.length === 0" kind="loading" />
      <WidgetState v-else-if="fetch.error.value" :error="fetch.error.value" :retry="fetch.retry" kind="error" />

      <NForm v-else :show-feedback="false" class="libci-form-sections" label-placement="top">
        <section
          :class="{ 'is-active': activeSection === 'pathDepth' }"
          class="libci-form-section"
          data-section="pathDepth"
        >
          <header class="libci-panel__section-title">
            <h3 class="libci-form-section__title">
              {{ t("feat.projectCiSettings.section.pathDepth") }}
            </h3>
          </header>
          <LcFormItem :label="t('entity.ciSettings.props.configPath.label')">
            <div class="libci-row">
              <NInput
                v-model:value="form.configPath"
                :disabled="!canWrite"
                :placeholder="
                  t('entity.ciSettings.props.configPath.placeholder', { DEFAULT: CI_DEFAULTS.REPO_CONFIG_PATH })
                "
                class="libci-row__grow"
                clearable
                @keydown.enter="saveOnEnter($event, 'REPO_CONFIG_PATH', form.configPath, 'configPath')"
              />
              <div class="libci-actions libci-actions--fixed libci-actions--quiet">
                <ActionButton
                  v-if="hasValue('REPO_CONFIG_PATH')"
                  :access-decision="() => canEdit"
                  :action="() => removeCiSetting('REPO_CONFIG_PATH')"
                  :aria-label="t('base.action.delete.label')"
                  :confirm-text="t('base.action.delete.label')"
                  :confirm-title="t('entity.ciSettings.action.delete.confirm')"
                  :icon="IconLucideTrash2"
                  :tooltip="t('base.action.delete.label')"
                  confirm
                  size="small"
                  tone="danger"
                />
                <ActionButton
                  :access-decision="() => fieldSaveDecision('configPath')"
                  :action="() => saveCiText('REPO_CONFIG_PATH', form.configPath)"
                  :icon="IconLucideSave"
                  :tooltip="t('base.action.save.label')"
                  size="small"
                  tone="brand"
                />
              </div>
            </div>
          </LcFormItem>
          <LcFormItem :label="t('entity.ciSettings.props.defaultBranch.label')">
            <div class="libci-row">
              <NInput
                v-model:value="form.defaultBranch"
                :disabled="!canWrite"
                :placeholder="
                  t('entity.ciSettings.props.defaultBranch.placeholder', { DEFAULT: CI_DEFAULTS.REPO_DEFAULT_BRANCH })
                "
                class="libci-row__grow"
                clearable
                @keydown.enter="saveOnEnter($event, 'REPO_DEFAULT_BRANCH', form.defaultBranch, 'defaultBranch')"
              />
              <div class="libci-actions libci-actions--fixed libci-actions--quiet">
                <ActionButton
                  v-if="hasValue('REPO_DEFAULT_BRANCH')"
                  :access-decision="() => canEdit"
                  :action="() => removeCiSetting('REPO_DEFAULT_BRANCH')"
                  :aria-label="t('base.action.delete.label')"
                  :confirm-text="t('base.action.delete.label')"
                  :confirm-title="t('entity.ciSettings.action.delete.confirm')"
                  :icon="IconLucideTrash2"
                  :tooltip="t('base.action.delete.label')"
                  confirm
                  size="small"
                  tone="danger"
                />
                <ActionButton
                  :access-decision="() => fieldSaveDecision('defaultBranch')"
                  :action="() => saveCiText('REPO_DEFAULT_BRANCH', form.defaultBranch)"
                  :icon="IconLucideSave"
                  :tooltip="t('base.action.save.label')"
                  size="small"
                  tone="brand"
                />
              </div>
            </div>
          </LcFormItem>
          <LcFormItem :label="t('entity.ciSettings.props.gitDepth.label')">
            <div class="libci-row">
              <NInputNumber
                v-model:value="form.gitDepth"
                :disabled="!canWrite"
                :keyboard="{ ArrowUp: false, ArrowDown: false }"
                :min="0"
                :placeholder="
                  t('entity.ciSettings.props.gitDepth.placeholder', { DEFAULT: CI_DEFAULTS.REPO_GIT_DEPTH })
                "
                :show-button="false"
                class="libci-row__grow"
                @keydown.enter="saveOnEnter($event, 'REPO_GIT_DEPTH', form.gitDepth, 'gitDepth')"
              />
              <div class="libci-actions libci-actions--fixed libci-actions--quiet">
                <ActionButton
                  v-if="hasValue('REPO_GIT_DEPTH')"
                  :access-decision="() => canEdit"
                  :action="() => removeCiSetting('REPO_GIT_DEPTH')"
                  :aria-label="t('base.action.delete.label')"
                  :confirm-text="t('base.action.delete.label')"
                  :confirm-title="t('entity.ciSettings.action.delete.confirm')"
                  :icon="IconLucideTrash2"
                  :tooltip="t('base.action.delete.label')"
                  confirm
                  size="small"
                  tone="danger"
                />
                <ActionButton
                  :access-decision="() => fieldSaveDecision('gitDepth')"
                  :action="() => saveCiText('REPO_GIT_DEPTH', form.gitDepth)"
                  :icon="IconLucideSave"
                  :tooltip="t('base.action.save.label')"
                  size="small"
                  tone="brand"
                />
              </div>
            </div>
          </LcFormItem>
        </section>

        <section
          :class="{ 'is-active': activeSection === 'protectedRefs' }"
          class="libci-form-section"
          data-section="protectedRefs"
        >
          <header class="libci-panel__section-title">
            <h3 class="libci-form-section__title">
              {{ t("feat.projectCiSettings.section.protectedRefs") }}
            </h3>
          </header>
          <RefRuleHint />
          <LcFormItem :show-label="false">
            <BranchMatchInput
              v-model="form.protectedRefs"
              :add-label="t('entity.ciSettings.action.addRef.label')"
              :confirm-delete="true"
              :confirm-delete-title="t('entity.ciSettings.action.deleteRef.confirm')"
              :disabled="!canWrite"
              :placeholder="t('entity.ciSettings.props.pattern.placeholder')"
            />
            <div class="libci-actions libci-actions--fixed libci-actions--quiet ci-settings__ref-actions">
              <ActionButton
                :access-decision="() => fieldSaveDecision('protectedRefs')"
                :action="() => saveProtectedRefs()"
                :icon="IconLucideSave"
                :tooltip="t('base.action.save.label')"
                size="small"
                tone="brand"
              />
            </div>
          </LcFormItem>
        </section>

        <section
          :class="{ 'is-active': activeSection === 'autoStrategy' }"
          class="libci-form-section"
          data-section="autoStrategy"
        >
          <header class="libci-panel__section-title">
            <h3 class="libci-form-section__title">
              {{ t("feat.projectCiSettings.section.autoStrategy") }}
            </h3>
          </header>
          <LcFormItem :show-label="false">
            <div class="libci-switch-row">
              <NSwitch
                :disabled="!canWrite"
                :loading="boolLoading('RUNNERS_SHARED_ENABLED')"
                :round="false"
                :rubber-band="false"
                :value="form.sharedEnabled"
                @update:value="
                  (v: boolean) => {
                    form.sharedEnabled = v;
                    void saveCiBool('RUNNERS_SHARED_ENABLED', v);
                  }
                "
              />
              <span class="libci-switch-row__name">{{ t("entity.ciSettings.props.sharedEnabled.label") }}</span>
              <span class="libci-switch-row__hint">{{ t("entity.ciSettings.props.sharedEnabled.hint") }}</span>
            </div>
          </LcFormItem>
          <LcFormItem :show-label="false">
            <div class="libci-switch-row">
              <NSwitch
                disabled
                :loading="boolLoading('WORKFLOW_AUTO_CANCEL')"
                :round="false"
                :rubber-band="false"
                :value="form.autoCancel"
                @update:value="
                  (v: boolean) => {
                    form.autoCancel = v;
                    void saveCiBool('WORKFLOW_AUTO_CANCEL', v);
                  }
                "
              />
              <span class="libci-switch-row__name">{{ t("entity.ciSettings.props.autoCancel.label") }}</span>
              <span class="libci-switch-row__hint">{{ t("entity.ciSettings.props.autoCancel.hint") }}</span>
            </div>
          </LcFormItem>
        </section>

        <section
          :class="{ 'is-active': activeSection === 'timeoutKeep' }"
          class="libci-form-section"
          data-section="timeoutKeep"
        >
          <header class="libci-panel__section-title">
            <h3 class="libci-form-section__title">
              {{ t("feat.projectCiSettings.section.timeoutKeep") }}
            </h3>
          </header>
          <LcFormItem :label="t('entity.ciSettings.props.buildTimeout.label')">
            <div class="libci-row">
              <NInputNumber
                v-model:value="form.buildTimeout"
                :disabled="!canWrite"
                :keyboard="{ ArrowUp: false, ArrowDown: false }"
                :min="0"
                :placeholder="
                  t('entity.ciSettings.props.buildTimeout.placeholder', { DEFAULT: CI_DEFAULTS.WORKFLOW_BUILD_TIMEOUT })
                "
                :show-button="false"
                class="libci-row__grow"
                @keydown.enter="saveOnEnter($event, 'WORKFLOW_BUILD_TIMEOUT', form.buildTimeout, 'buildTimeout')"
              />
              <div class="libci-actions libci-actions--fixed libci-actions--quiet">
                <ActionButton
                  v-if="hasValue('WORKFLOW_BUILD_TIMEOUT')"
                  :access-decision="() => canEdit"
                  :action="() => removeCiSetting('WORKFLOW_BUILD_TIMEOUT')"
                  :aria-label="t('base.action.delete.label')"
                  :confirm-text="t('base.action.delete.label')"
                  :confirm-title="t('entity.ciSettings.action.delete.confirm')"
                  :icon="IconLucideTrash2"
                  :tooltip="t('base.action.delete.label')"
                  confirm
                  size="small"
                  tone="danger"
                />
                <ActionButton
                  :access-decision="() => fieldSaveDecision('buildTimeout')"
                  :action="() => saveCiText('WORKFLOW_BUILD_TIMEOUT', form.buildTimeout)"
                  :icon="IconLucideSave"
                  :tooltip="t('base.action.save.label')"
                  size="small"
                  tone="brand"
                />
              </div>
            </div>
          </LcFormItem>
          <LcFormItem :show-label="false">
            <div class="libci-switch-row">
              <NSwitch
                disabled
                :loading="boolLoading('STORAGE_KEEP_LATEST_ARTIFACT')"
                :round="false"
                :rubber-band="false"
                :value="form.keepLatestArtifact"
                @update:value="
                  (v: boolean) => {
                    form.keepLatestArtifact = v;
                    void saveCiBool('STORAGE_KEEP_LATEST_ARTIFACT', v);
                  }
                "
              />
              <span class="libci-switch-row__name">{{ t("entity.ciSettings.props.keepLatestArtifact.label") }}</span>
              <span class="libci-switch-row__hint">{{ t("entity.ciSettings.props.keepLatestArtifact.hint") }}</span>
            </div>
          </LcFormItem>
        </section>
      </NForm>
    </LcSectionLayout>
  </div>
</template>

<style scoped>
.repo-home__ci-settings {
  flex: 1 1 auto;
  min-height: 0;
  overflow: auto;
}

.ci-settings__ref-actions {
  margin-top: var(--space-sm);
}
</style>
