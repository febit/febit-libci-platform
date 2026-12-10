<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { SectionNavItem } from "@/shared/components/ui/sectionNav";
import type { GitRepoCloneCredSlice } from "../components/quickLinkForm";
import type { CredChange, CredentialSaveOutcome, CredentialSavePlan } from "../components/gitRepoCredentialForm";
import {
  credentialChangesForUpdate,
  credentialOutcome,
  emptyPasswordCredential,
  emptySshKeyCredential,
} from "../components/gitRepoCredentialForm";
import type {
  CiSettingsVO,
  GitRefVO,
  GitRepoBasicForm,
  GitRepoBasicVO,
  GitRepoBrief,
  GitRepoCardData,
  GitRepoPasswordCredentialInput,
  GitRepoSourceAttrsForm,
  GitRepoSourceAttrsVO,
  GitRepoSshKeyCredentialInput,
  GitRepoUrlsForm,
  GitRepoUrlsVO,
  PasswordCredentialVO,
  SshKeyCredentialVO,
} from "@/api/schema";
import type { AccessDecision } from "@/domain/permission";
import { dirtySaveDecision, higherPermissionDecision } from "@/domain/permission";
import { NForm, NInput, NInputNumber } from "naive-ui";
import { computed, ref, watch } from "vue";
import { useRouter } from "vue-router";
import IconLucideAlertTriangle from "~icons/lucide/alert-triangle";
import IconLucideArchive from "~icons/lucide/archive";
import IconLucideArchiveRestore from "~icons/lucide/archive-restore";
import IconLucideGitCommit from "~icons/lucide/git-commit";
import IconLucideInfo from "~icons/lucide/info";
import IconLucideLink from "~icons/lucide/link";
import IconLucideSave from "~icons/lucide/save";
import IconLucideTags from "~icons/lucide/tags";
import IconLucideUnlink from "~icons/lucide/unlink";
import { GitRepoCiSettingsApi, GitRepoRefApi, GitReposApi } from "@/api";
import { useGitRepoQuickLinkCleanup, useProjectScope, useSectionScrollSpy } from "@/composables";
import { provideFormModel, useFormModel } from "@/shared/form/useFormModel";
import { useFeedback } from "@/shared/composables/useFeedback";
import { useFetch } from "@/shared/composables/useFetch";
import { useMutation } from "@/shared/composables/useMutation";
import { ProjScope } from "@/domain/project-scopes";
import { emptyText, emptyTextToUndefined, NO_AUTOFILL_INPUT_PROPS } from "@/shared/form";
import LcFormErrorTip from "@/shared/form/LcFormErrorTip.vue";
import { fromPromise } from "@/shared/source";
import { projectSectionPath } from "@/router/projectRoutes";
import { gitRepoEditSchema } from "@/validation";
import GitRepoCloneCredentialSection from "../components/GitRepoCloneCredentialSection.vue";
import GitRepoLifecycleDrawer from "../components/GitRepoLifecycleDrawer.vue";

const props = defineProps<{ repoId: string }>();
const emit = defineEmits<{ (e: "updated"): void }>();

const { t } = useI18n();
const { message, modal } = useFeedback();
const router = useRouter();
const project = useProjectScope();

const repoFetch = useFetch<GitRepoBrief>(() => GitReposApi.find({ repoId: props.repoId }), {
  immediate: true,
  errorsToCaller: true,
  onSuccess: r => {
    basicForm.reset(toBasic(r));
    attrsForm.reset(toAttrs({ ...r, repoId: r.sourceRepoId }));
    cloneCredForm.reset(toCloneCred(r));
  },
});
// Credential status (configured / key type / username) lives on the persisted brief, not the edit form.
// Keep a view copy the credential mutation can update, while still following a real reload of the brief.
const repo = ref<GitRepoBrief | null>(null);
watch(
  () => repoFetch.lastData.value,
  data => {
    repo.value = data ?? null;
  },
  { immediate: true },
);
const canManage = computed<AccessDecision>(() =>
  higherPermissionDecision(project.can(ProjScope.GitRepoManageIntegration), t("base.action.higherPermission.tooltip")),
);
const isArchived = computed(() => repo.value?.archived === true);
const projectArchived = computed(() => project.brief?.archived === true);
const dangerDecision = computed<AccessDecision>(() =>
  projectArchived.value ? t("base.status.archivedReadonly") : canManage.value,
);
const writeDecision = computed<AccessDecision>(() =>
  isArchived.value ? t("feat.projectGitRepoHome.archivedReadonly") : canManage.value,
);

function sectionSaveDecision(dirty: boolean): AccessDecision {
  return dirtySaveDecision(writeDecision.value, dirty, t("base.action.save.tooltip"));
}

function anyDirty(isDirty: (path: string) => boolean, fields: readonly string[]): boolean {
  return fields.some(field => isDirty(field));
}

const refsFetch = useFetch<GitRefVO[]>(
  () => fromPromise(GitRepoRefApi.list({ repoId: props.repoId, body: {} })).map(result => result.rows),
  {
    immediate: true,
    errorsToCaller: true,
  },
);
const settingsFetch = useFetch<CiSettingsVO[]>(() => GitRepoCiSettingsApi.list({ repoId: props.repoId, body: {} }), {
  immediate: true,
  errorsToCaller: true,
});

// Panel-level loading on the first load only: a stale-data reload would unmount the form and lose unsaved input.
const loading = computed(
  () =>
    (refsFetch.lastData.value === undefined && refsFetch.loading.value)
    || (settingsFetch.lastData.value === undefined && settingsFetch.loading.value)
    || (repoFetch.lastData.value === undefined && repoFetch.loading.value),
);
const panelError = computed(() => settingsFetch.error.value ?? repoFetch.error.value);

function reload(): Promise<unknown> {
  return Promise.all([refsFetch.run(), settingsFetch.run(), repoFetch.run()]);
}

const basicForm = useFormModel<GitRepoBasicForm>({
  defaultValues: () => ({ name: "", path: "", description: undefined, cmdbUid: undefined }),
  schema: gitRepoEditSchema,
  normalize: { description: emptyText, cmdbUid: emptyText },
  highlightChanged: true,
});
const basicSaveDecision = computed(() => sectionSaveDecision(basicForm.dirty));
const basicSave = useMutation<GitRepoBasicForm, GitRepoBasicVO>(
  body => GitReposApi.updateBasic({ repoId: props.repoId, body }),
  {
    errorsToCaller: true,
    fieldSink: err => basicForm.validation.fieldSink(err),
    onSuccess: r => {
      basicForm.reset(toBasic(r));
      message({ kind: "success", message: t("feat.projectGitRepoHome.feedback.saved") });
      emit("updated");
    },
  },
);

function toBasic(repo: GitRepoBasicVO): GitRepoBasicForm {
  return {
    name: repo.name ?? "",
    path: repo.path,
    description: repo.description ?? undefined,
    cmdbUid: repo.cmdbUid ?? undefined,
  };
}

function saveBasic(): Promise<boolean> {
  if (!basicForm.validation.validate()) {
    return Promise.resolve(false);
  }
  return basicSave.run(basicForm.value).then(r => r.ok);
}

const attrsForm = useFormModel<GitRepoSourceAttrsForm>({
  defaultValues: () => ({
    repoId: undefined,
    namespaceId: undefined,
    namespacePath: undefined,
    rootNamespaceId: undefined,
    rootNamespacePath: undefined,
    orgId: undefined,
    orgPath: undefined,
    homeUrl: undefined,
  }),
  normalize: {
    homeUrl: emptyText,
    namespacePath: emptyText,
    rootNamespacePath: emptyText,
    orgPath: emptyText,
  },
  highlightChanged: true,
});
const attrsSaveDecision = computed(() => sectionSaveDecision(attrsForm.dirty));
const attrsSave = useMutation<GitRepoSourceAttrsForm, GitRepoSourceAttrsVO>(
  body => GitReposApi.updateSourceAttrs({ repoId: props.repoId, body }),
  {
    errorsToCaller: true,
    fieldSink: err => attrsForm.validation.fieldSink(err),
    onSuccess: r => {
      attrsForm.reset(toAttrs(r));
      message({ kind: "success", message: t("feat.projectGitRepoHome.feedback.saved") });
      emit("updated");
    },
  },
);

function toAttrs(repo: GitRepoSourceAttrsVO): GitRepoSourceAttrsForm {
  return {
    repoId: repo.repoId ?? undefined,
    namespaceId: repo.namespaceId ?? undefined,
    namespacePath: repo.namespacePath ?? undefined,
    rootNamespaceId: repo.rootNamespaceId ?? undefined,
    rootNamespacePath: repo.rootNamespacePath ?? undefined,
    orgId: repo.orgId ?? undefined,
    orgPath: repo.orgPath ?? undefined,
    homeUrl: repo.homeUrl ?? undefined,
  };
}

function saveAttrs(): Promise<boolean> {
  return attrsSave.run(attrsForm.value).then(r => r.ok);
}

// Templates unwrap top-level refs: the FormModel must reach LcFormScope through a plain object.
const hosts = { basic: basicForm, attrs: attrsForm };

const CLONE_DIRTY_FIELDS = ["urlSsh", "urlHttp", "urlHttps"] as const;
const CREDENTIAL_DIRTY_FIELDS = ["sshMode", "sshKeyCredential", "passwordMode", "passwordCredential"] as const;
const cloneCredForm = useFormModel<GitRepoCloneCredSlice>({
  defaultValues: emptyCloneCred,
  normalize: {
    urlSsh: emptyTextToUndefined,
    urlHttp: emptyTextToUndefined,
    urlHttps: emptyTextToUndefined,
  },
  highlightChanged: true,
});
provideFormModel(cloneCredForm);
const cloneDirty = computed(() => anyDirty(cloneCredForm.isDirty, CLONE_DIRTY_FIELDS));
const credentialDirty = computed(() => anyDirty(cloneCredForm.isDirty, CREDENTIAL_DIRTY_FIELDS));
const connectionDirty = computed(() => cloneDirty.value || credentialDirty.value);
const connectionSaveDecision = computed(() => sectionSaveDecision(connectionDirty.value));

function emptyCloneCred(): GitRepoCloneCredSlice {
  return {
    urlSsh: undefined,
    urlHttp: undefined,
    urlHttps: undefined,
    sshKeyCredential: emptySshKeyCredential(),
    passwordCredential: emptyPasswordCredential(),
    sshMode: undefined,
    passwordMode: undefined,
  };
}

function toCloneCred(repo: GitRepoBrief): GitRepoCloneCredSlice {
  return {
    urlSsh: repo.urlSsh ?? undefined,
    urlHttp: repo.urlHttp ?? undefined,
    urlHttps: repo.urlHttps ?? undefined,
    sshKeyCredential: emptySshKeyCredential(),
    passwordCredential: emptyPasswordCredential(repo.passwordCredential?.username ?? ""),
    sshMode: undefined,
    passwordMode: undefined,
  };
}

const cloneSave = useMutation<GitRepoUrlsForm, GitRepoUrlsVO>(
  body => GitReposApi.updateUrls({ repoId: props.repoId, body }),
  {
    errorsToCaller: true,
    fieldSink: err => cloneCredForm.validation.fieldSink(err),
    onSuccess: r => {
      cloneCredForm.value.urlSsh = r.ssh ?? undefined;
      cloneCredForm.value.urlHttp = r.http ?? undefined;
      cloneCredForm.value.urlHttps = r.https ?? undefined;
      cloneCredForm.markFieldClean("urlSsh");
      cloneCredForm.markFieldClean("urlHttp");
      cloneCredForm.markFieldClean("urlHttps");
      if (repo.value) {
        repo.value = {
          ...repo.value,
          urlSsh: r.ssh ?? undefined,
          urlHttp: r.http ?? undefined,
          urlHttps: r.https ?? undefined,
        };
      }
    },
  },
);

function saveClone(): Promise<boolean> {
  return cloneSave
    .run({
      ssh: cloneCredForm.value.urlSsh ?? undefined,
      http: cloneCredForm.value.urlHttp ?? undefined,
      https: cloneCredForm.value.urlHttps ?? undefined,
    })
    .then(r => r.ok);
}

async function applySshChange(
  change: CredChange<GitRepoSshKeyCredentialInput>,
): Promise<SshKeyCredentialVO | null | undefined> {
  switch (change.op) {
    case "keep":
      return undefined;
    case "set":
      return GitReposApi.setSshCredential({ repoId: props.repoId, body: change.value });
    case "clear":
      await GitReposApi.clearSshCredential({ repoId: props.repoId });
      return null;
  }
}

async function applyPasswordChange(
  change: CredChange<GitRepoPasswordCredentialInput>,
): Promise<PasswordCredentialVO | null | undefined> {
  switch (change.op) {
    case "keep":
      return undefined;
    case "set":
      return GitReposApi.setPasswordCredential({ repoId: props.repoId, body: change.value });
    case "clear":
      await GitReposApi.clearPasswordCredential({ repoId: props.repoId });
      return null;
  }
}

const saveOutcome = ref<CredentialSaveOutcome | null>(null);

function resetSshDraft(): void {
  cloneCredForm.value.sshKeyCredential = emptySshKeyCredential();
  cloneCredForm.value.sshMode = undefined;
}

function resetPasswordDraft(username: string): void {
  cloneCredForm.value.passwordCredential = emptyPasswordCredential(username);
  cloneCredForm.value.passwordMode = undefined;
  cloneCredForm.markFieldClean("passwordCredential.username");
}

const credSave = useMutation<CredentialSavePlan, GitRepoBrief>(
  async plan => {
    saveOutcome.value = null;
    const [ssh, password] = await Promise.all([
      applySshChange(plan.ssh).then(
        value => ({ ok: true as const, value }),
        error => ({ ok: false as const, error }),
      ),
      applyPasswordChange(plan.password).then(
        value => ({ ok: true as const, value }),
        error => ({ ok: false as const, error }),
      ),
    ]);
    const base = repo.value ?? (await GitReposApi.find({ repoId: props.repoId }));
    const next: GitRepoBrief = {
      ...base,
      sshKeyCredential: ssh.ok ? (ssh.value ?? undefined) : base.sshKeyCredential,
      passwordCredential: password.ok ? (password.value ?? undefined) : base.passwordCredential,
    };
    repo.value = next;
    saveOutcome.value = credentialOutcome(plan, ssh.ok, password.ok);
    if (!ssh.ok) {
      throw ssh.error;
    }
    if (!password.ok) {
      throw password.error;
    }
    return next;
  },
  {
    errorsToCaller: true,
    fieldSink: err => cloneCredForm.validation.fieldSink(err),
    onSettled: () => {
      const outcome = saveOutcome.value;
      const brief = repo.value;
      if (!outcome || !brief) {
        return;
      }
      const failed = outcome.ssh === "failed" || outcome.password === "failed";
      const changed = outcome.ssh === "applied" || outcome.password === "applied";
      if (failed) {
        if (outcome.ssh === "applied") {
          resetSshDraft();
        }
        if (outcome.password === "applied") {
          resetPasswordDraft(brief.passwordCredential?.username ?? "");
        }
        if (changed) {
          message({ kind: "warning", message: t("feat.projectGitRepos.feedback.credentialPartialSaved.title") });
        }
      } else {
        resetSshDraft();
        resetPasswordDraft(brief.passwordCredential?.username ?? "");
      }
    },
  },
);

function saveCredential(plan: CredentialSavePlan): Promise<boolean> {
  return credSave.run(plan).then(r => r.ok);
}

const connectionError = computed(() => credSave.error.value ?? cloneSave.error.value);

async function saveConnection(): Promise<boolean> {
  credSave.reset();
  cloneSave.reset();
  const plan = credentialChangesForUpdate(cloneCredForm.value);
  const hasCredentialChanges = plan.ssh.op !== "keep" || plan.password.op !== "keep";
  const hasUrlChanges = cloneDirty.value;
  const credentialsOk = hasCredentialChanges ? await saveCredential(plan) : true;
  const urlsOk = hasUrlChanges ? await saveClone() : true;
  const credentialApplied =
    hasCredentialChanges && (saveOutcome.value?.ssh === "applied" || saveOutcome.value?.password === "applied");
  if (credentialApplied || (hasUrlChanges && urlsOk)) {
    emit("updated");
  }
  if (credentialsOk && urlsOk && (hasCredentialChanges || hasUrlChanges)) {
    message({ kind: "success", message: t("feat.projectGitRepoHome.feedback.saved") });
  }
  return credentialsOk && urlsOk;
}

const branchOptions = computed(() =>
  (refsFetch.lastData.value ?? [])
    .filter(r => r.kind === "BRANCH" && r.name)
    .map(r => ({ label: r.name as string, value: r.name as string })),
);
const defaultBranch = computed(
  () => (settingsFetch.lastData.value ?? []).find(s => s.key === "REPO_DEFAULT_BRANCH")?.value as string | undefined,
);

const defaultBranchMutation = useMutation<string, CiSettingsVO>(
  value => GitRepoCiSettingsApi.upsert({ repoId: props.repoId, key: "REPO_DEFAULT_BRANCH", body: { value } }),
  {
    onSuccess: () => {
      void reload();
      message({ kind: "success", message: t("feat.projectGitRepoHome.feedback.defaultBranchUpdated") });
    },
  },
);

async function onDefaultBranchChange(value: string | null) {
  if (!value) {
    return;
  }
  await defaultBranchMutation.run(value);
}

const { needsCleanup, cleanupForUnbind } = useGitRepoQuickLinkCleanup();
type LifecycleMode = "archive" | "unbind";
const showLifecycle = ref(false);
const lifecycleMode = ref<LifecycleMode>("unbind");
const lifecycleRepo = ref<GitRepoCardData>({ id: 0, projectId: 0, name: "", path: "" });

function openLifecycle(mode: LifecycleMode, target: GitRepoCardData): Promise<boolean> {
  lifecycleMode.value = mode;
  lifecycleRepo.value = target;
  showLifecycle.value = true;
  return Promise.resolve(true);
}

function openArchive(): Promise<boolean> {
  return repo.value ? openLifecycle("archive", repo.value) : Promise.resolve(false);
}

function openUnbind(): Promise<boolean> {
  return repo.value ? openLifecycle("unbind", repo.value) : Promise.resolve(false);
}

function unbindCleanup(): Promise<void> {
  return cleanupForUnbind(lifecycleRepo.value);
}

const unarchiveMutation = useMutation<string, void>(repoId => GitReposApi.unarchive({ repoId }), {
  onSuccess: () => {
    message({ kind: "success", message: t("feat.projectGitRepos.feedback.unarchived.title") });
    void reload();
    emit("updated");
  },
});

async function unarchiveRepo(): Promise<boolean> {
  const target = repo.value;
  if (!target) {
    return false;
  }
  const confirmed = await modal({
    type: "warning",
    title: t("feat.projectGitRepos.lifecycle.unarchive.confirm.title"),
    message: t("feat.projectGitRepos.lifecycle.unarchive.confirm.message", { name: target.name ?? target.path }),
    confirmText: t("base.action.unarchive.label"),
  });
  if (!confirmed) {
    return false;
  }
  const result = await unarchiveMutation.run(String(target.id));
  return result.ok;
}

function onLifecycleCompleted(mode: LifecycleMode): void {
  if (mode === "archive") {
    void reload();
    emit("updated");
    return;
  }
  const fullPath = project.brief?.fullPath;
  if (fullPath) {
    void router.push(projectSectionPath(fullPath, "git-repos"));
  }
}

const SECTION_KEYS = ["basic", "sourceAttrs", "connection", "defaultBranch", "danger"] as const;
type SectionKey = (typeof SECTION_KEYS)[number];
const sections = computed<SectionNavItem<SectionKey>[]>(() => [
  { key: "basic", label: t("feat.projectGitRepoHome.settings.basic"), icon: IconLucideInfo },
  { key: "sourceAttrs", label: t("feat.projectGitRepoHome.settings.sourceAttrs"), icon: IconLucideTags },
  { key: "connection", label: t("feat.projectGitRepos.section.connection"), icon: IconLucideLink },
  { key: "defaultBranch", label: t("feat.projectGitRepoHome.settings.defaultBranch"), icon: IconLucideGitCommit },
  { key: "danger", label: t("feat.projectGitRepoHome.settings.danger"), icon: IconLucideAlertTriangle, danger: true },
]);

const panelRef = ref<HTMLElement | null>(null);
const { activeSection, scrollToSection } = useSectionScrollSpy(SECTION_KEYS, { scrollContainer: panelRef });
</script>

<template>
  <div ref="panelRef" class="repo-home__settings libci-generic-settings libci-generic-settings--loose">
    <LcSectionLayout
      :active="activeSection"
      :items="sections"
      :nav-label="t('feat.nav.settings')"
      gap
      @select="scrollToSection"
    >
      <WidgetState v-if="loading" kind="loading" />
      <WidgetState v-else-if="panelError" :error="panelError" :retry="reload" kind="error" />

      <NForm v-else :show-feedback="false" autocomplete="off" class="libci-form-sections" label-placement="top">
        <section :class="{ 'is-active': activeSection === 'basic' }" class="libci-form-section" data-section="basic">
          <header class="libci-panel__section-title">
            <h3 class="libci-form-section__title">
              {{ t("feat.projectGitRepoHome.settings.basic") }}
            </h3>
          </header>
          <LcFormScope :form="hosts.basic">
            <LcFormItem :label="t('base.props.path')" path="path">
              <NInput
                v-model:value="basicForm.path"
                :input-props="NO_AUTOFILL_INPUT_PROPS"
                :placeholder="t('entity.gitRepo.props.path.placeholder')"
              />
            </LcFormItem>
            <LcFormItem :label="t('base.props.name')" path="name">
              <NInput
                v-model:value="basicForm.name"
                :input-props="NO_AUTOFILL_INPUT_PROPS"
                :placeholder="t('entity.gitRepo.props.name.placeholder')"
              />
            </LcFormItem>
            <LcFormItem :label="t('base.props.description')" path="description">
              <NInput
                v-model:value="basicForm.description"
                :autosize="{ minRows: 2, maxRows: 4 }"
                :input-props="NO_AUTOFILL_INPUT_PROPS"
                :placeholder="t('entity.gitRepo.props.description.placeholder')"
                type="textarea"
              />
            </LcFormItem>
            <LcFormItem :label="t('entity.gitRepo.props.cmdbUid.label')" path="cmdbUid">
              <NInput v-model:value="basicForm.cmdbUid" :input-props="NO_AUTOFILL_INPUT_PROPS" />
            </LcFormItem>
            <div class="libci-form-section__actions">
              <LcFormErrorTip v-if="basicSave.error.value" :error="basicSave.error.value" />
              <ActionButton
                :access-decision="() => basicSaveDecision"
                :action="saveBasic"
                :icon="IconLucideSave"
                size="small"
                tone="brand"
              >
                {{ t("base.action.save.label") }}
              </ActionButton>
            </div>
          </LcFormScope>
        </section>

        <section
          :class="{ 'is-active': activeSection === 'sourceAttrs' }"
          class="libci-form-section"
          data-section="sourceAttrs"
        >
          <header class="libci-panel__section-title">
            <h3 class="libci-form-section__title">
              {{ t("feat.projectGitRepoHome.settings.sourceAttrs") }}
            </h3>
          </header>
          <LcFormScope :form="hosts.attrs">
            <LcFormItem :label="t('entity.gitRepo.props.sourceAttrs.homeUrl.label')" path="homeUrl">
              <NInput v-model:value="attrsForm.homeUrl" :input-props="NO_AUTOFILL_INPUT_PROPS" />
            </LcFormItem>
            <LcFormItem :label="t('entity.gitRepo.props.sourceAttrs.gitRepoId.label')" path="repoId">
              <NInputNumber
                v-model:value="attrsForm.repoId"
                :keyboard="{ ArrowUp: false, ArrowDown: false }"
                :show-button="false"
                style="width: 100%"
              />
            </LcFormItem>
            <LcFormItem :label="t('entity.gitRepo.props.sourceAttrs.namespaceId.label')" path="namespaceId">
              <NInputNumber
                v-model:value="attrsForm.namespaceId"
                :keyboard="{ ArrowUp: false, ArrowDown: false }"
                :show-button="false"
                style="width: 100%"
              />
            </LcFormItem>
            <LcFormItem :label="t('entity.gitRepo.props.sourceAttrs.namespacePath.label')" path="namespacePath">
              <NInput v-model:value="attrsForm.namespacePath" :input-props="NO_AUTOFILL_INPUT_PROPS" />
            </LcFormItem>
            <LcFormItem :label="t('entity.gitRepo.props.sourceAttrs.rootNamespaceId.label')" path="rootNamespaceId">
              <NInputNumber
                v-model:value="attrsForm.rootNamespaceId"
                :keyboard="{ ArrowUp: false, ArrowDown: false }"
                :show-button="false"
                style="width: 100%"
              />
            </LcFormItem>
            <LcFormItem :label="t('entity.gitRepo.props.sourceAttrs.rootNamespacePath.label')" path="rootNamespacePath">
              <NInput v-model:value="attrsForm.rootNamespacePath" :input-props="NO_AUTOFILL_INPUT_PROPS" />
            </LcFormItem>
            <LcFormItem :label="t('entity.gitRepo.props.sourceAttrs.orgId.label')" path="orgId">
              <NInputNumber
                v-model:value="attrsForm.orgId"
                :keyboard="{ ArrowUp: false, ArrowDown: false }"
                :show-button="false"
                style="width: 100%"
              />
            </LcFormItem>
            <LcFormItem :label="t('entity.gitRepo.props.sourceAttrs.orgPath.label')" path="orgPath">
              <NInput v-model:value="attrsForm.orgPath" :input-props="NO_AUTOFILL_INPUT_PROPS" />
            </LcFormItem>
            <div class="libci-form-section__actions">
              <LcFormErrorTip v-if="attrsSave.error.value" :error="attrsSave.error.value" />
              <ActionButton
                :access-decision="() => attrsSaveDecision"
                :action="saveAttrs"
                :icon="IconLucideSave"
                size="small"
                tone="brand"
              >
                {{ t("base.action.save.label") }}
              </ActionButton>
            </div>
          </LcFormScope>
        </section>

        <section
          :class="{ 'is-active': activeSection === 'connection' }"
          class="libci-form-section"
          data-section="connection"
        >
          <header class="libci-panel__section-title">
            <h3 class="libci-form-section__title">
              {{ t("feat.projectGitRepos.section.connection") }}
            </h3>
          </header>
          <GitRepoCloneCredentialSection :readonly="isArchived" :repo="repo" />
          <div class="libci-form-section__actions">
            <LcFormErrorTip v-if="connectionError" :error="connectionError" />
            <ActionButton
              :access-decision="() => connectionSaveDecision"
              :action="saveConnection"
              :icon="IconLucideSave"
              size="small"
              tone="brand"
            >
              {{ t("base.action.save.label") }}
            </ActionButton>
          </div>
        </section>

        <section
          :class="{ 'is-active': activeSection === 'defaultBranch' }"
          class="libci-form-section"
          data-section="defaultBranch"
        >
          <div class="settings__default-branch-row">
            <header class="libci-panel__section-title">
              <h3 class="libci-form-section__title">
                {{ t("feat.projectGitRepoHome.settings.defaultBranch") }}
              </h3>
              <p class="libci-form-section__title--sub">
                {{ t("feat.projectGitRepoHome.settings.defaultBranchHint") }}
              </p>
            </header>
            <div class="settings__default-branch-control">
              <NSelect
                :disabled="isArchived"
                :options="branchOptions"
                :placeholder="t('feat.projectGitRepoHome.header.noDefaultBranch')"
                :value="defaultBranch ?? null"
                style="width: 100%"
                @update:value="onDefaultBranchChange"
              />
              <LcInlineError v-if="refsFetch.error.value" :error="refsFetch.error.value" :retry="refsFetch.retry" />
            </div>
          </div>
        </section>

        <section
          :class="{ 'is-active': activeSection === 'danger' }"
          class="libci-form-section libci-form-section--danger"
          data-section="danger"
        >
          <header class="libci-panel__section-title">
            <h3 class="libci-form-section__title">
              {{ t("feat.projectGitRepoHome.settings.danger") }}
            </h3>
          </header>
          <LcFormItem :label="t('feat.projectGitRepoHome.settings.archive')">
            <p class="libci-muted">
              {{ t("feat.projectGitRepoHome.settings.archiveHint") }}
            </p>
            <div class="libci-actions libci-actions--fixed">
              <ActionButton
                :access-decision="() => dangerDecision"
                :action="repo?.archived ? unarchiveRepo : openArchive"
                :icon="repo?.archived ? IconLucideArchiveRestore : IconLucideArchive"
                tone="warning"
              >
                {{ repo?.archived ? t("feat.projectGitRepos.action.unarchive.label") : t("base.action.archive.label") }}
              </ActionButton>
            </div>
          </LcFormItem>
          <LcFormItem :label="t('feat.projectGitRepoHome.settings.unlink')">
            <p class="libci-muted">
              {{ t("feat.projectGitRepoHome.settings.deleteHint") }}
            </p>
            <div class="libci-actions libci-actions--fixed">
              <ActionButton
                :access-decision="() => dangerDecision"
                :action="openUnbind"
                :icon="IconLucideUnlink"
                tone="danger"
              >
                {{ t("entity.gitRepo.action.unbind.label") }}
              </ActionButton>
            </div>
          </LcFormItem>
        </section>
      </NForm>
    </LcSectionLayout>

    <GitRepoLifecycleDrawer
      v-model:show="showLifecycle"
      :before-unbind="lifecycleMode === 'unbind' && needsCleanup(lifecycleRepo) ? unbindCleanup : undefined"
      :mode="lifecycleMode"
      :repo="lifecycleRepo"
      @completed="onLifecycleCompleted"
    />
  </div>
</template>

<style scoped>
.repo-home__settings {
  flex: 1 1 auto;
  min-height: 0;
  overflow: auto;
}

.settings__default-branch-row {
  align-items: center;
  display: flex;
  gap: var(--space-md);
  justify-content: space-between;
}

.settings__default-branch-control {
  align-items: flex-end;
  display: flex;
  flex-direction: column;
  flex-shrink: 0;
  gap: var(--space-xs);
  width: 320px;
}
</style>
