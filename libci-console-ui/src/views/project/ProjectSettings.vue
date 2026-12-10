<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import { missingContextError } from "@/shared/http/error";
import type { ProjectPathForm, ProjectUpdateForm, ProjectVisibilityForm, ProjectVO } from "@/api/schema";

import type { AppError } from "@/shared/contract";
import type { AccessDecision } from "@/domain/permission";
import { dirtySaveDecision, higherPermissionDecision } from "@/domain/permission";
import type { SectionNavItem } from "@/shared/components/ui/sectionNav";
import { NForm, NInput } from "naive-ui";
import IconLucideAlertTriangle from "~icons/lucide/alert-triangle";
import IconLucideArchive from "~icons/lucide/archive";
import IconLucideArchiveRestore from "~icons/lucide/archive-restore";

import IconLucideImage from "~icons/lucide/image";
import IconLucideLink from "~icons/lucide/link";
import IconLucidePencil from "~icons/lucide/pencil";
import IconLucideSave from "~icons/lucide/save";
import IconLucideSlidersHorizontal from "~icons/lucide/sliders-horizontal";
import IconLucideTrash2 from "~icons/lucide/trash2";
import { ProjectsApi } from "@/api";
import { useProjectArchiveConfirm, useProjectScope, useSectionScrollSpy } from "@/composables";
import { emptyText, LC_FORM_MODEL_KEY, useFormModel } from "@/shared/form/useFormModel";
import { useFeedback } from "@/shared/composables/useFeedback";
import { useMutation } from "@/shared/composables/useMutation";
import { usePageTitle } from "@/shared/composables/usePageTitle";
import { ENUMS } from "@/components/meta/enums";
import { projectFormsFromBrief } from "@/domain/project";
import { ProjScope } from "@/domain/project-scopes";
import ProjectLifecycleDrawer from "@/views/project/components/ProjectLifecycleDrawer.vue";
import { PROJECT_FULL_PATH_PARAM, projectSectionPath } from "@/router/projectRoutes";
import LcStrictConfirmModal from "@/components/ui/LcStrictConfirmModal.vue";
import { useProjectStore } from "@/stores/project";
import { pathRules, projectBasicSchema } from "@/validation";

const route = useRoute();
const router = useRouter();
const projectStore = useProjectStore();
const { message } = useFeedback();
const confirmArchive = useProjectArchiveConfirm();
const { t } = useI18n();

const project = useProjectScope();

usePageTitle(() =>
  project.brief ? t("feat.projectSettings.title", { name: project.brief.name ?? project.brief?.fullPath }) : null,
);

const canDelete = computed(() => project.can(ProjScope.Delete));

const canManageSettings = computed<AccessDecision>(() =>
  higherPermissionDecision(project.can(ProjScope.ManageSettings), t("base.action.higherPermission.tooltip")),
);

const archived = computed(() => project.brief?.archived === true);
const writeDecision = computed<AccessDecision>(() =>
  archived.value ? t("base.status.archivedReadonly") : canManageSettings.value,
);
const deleteDecision = computed<AccessDecision>(() =>
  canDelete.value ? true : t("feat.projectSettings.action.delete.tooltip"),
);
// Only a strictly true AccessDecision grants access: the string form means "denied".
// Archived projects still allow editing basic info; other sections use writeDecision/deleteDecision.
const manageDisabled = computed(() => canManageSettings.value !== true);

const settingsForm = useFormModel({
  defaultValues: (): ProjectUpdateForm => ({
    name: "",
    description: "",
  }),
  schema: projectBasicSchema,
  normalize: { description: emptyText },
  highlightChanged: true,
});
provide(LC_FORM_MODEL_KEY, settingsForm);
// Templates auto-unwrap top-level refs: the dirty flag must be exposed as a non-ref handle.
const formDirty = computed(() => settingsForm.dirty);
const saveDecision = computed<AccessDecision>(() =>
  dirtySaveDecision(canManageSettings.value, formDirty.value, t("base.action.save.tooltip")),
);

// Kept outside the main form: it applies immediately and must not pollute the dirty state.
const visibilityValue = ref<ProjectVisibilityForm["visibility"]>("PRIVATE");
const appliedVisibility = ref<ProjectVisibilityForm["visibility"]>("PRIVATE");
const confirmedVisibility = ref<ProjectVisibilityForm["visibility"]>("PRIVATE");
const visibilityConfirmShow = ref(false);
const pendingVisibility = ref<ProjectVisibilityForm["visibility"]>("PRIVATE");

function syncFromBrief(brief: ProjectVO) {
  const seed = projectFormsFromBrief(brief);
  settingsForm.reset(seed.basic);
  visibilityValue.value = seed.visibility.visibility;
  appliedVisibility.value = seed.visibility.visibility;
  confirmedVisibility.value = seed.visibility.visibility;
}

watch(
  () => project.brief,
  brief => {
    if (brief) {
      syncFromBrief(brief);
    }
  },
  { immediate: true },
);

const SECTION_KEYS = ["general", "avatar", "danger"] as const;
type SectionKey = (typeof SECTION_KEYS)[number];

const sections = computed<SectionNavItem<SectionKey>[]>(() => [
  { key: "general", label: t("feat.projectSettings.section.general.title"), icon: IconLucideSlidersHorizontal },
  { key: "avatar", label: t("feat.projectSettings.section.avatar"), icon: IconLucideImage },
  { key: "danger", label: t("feat.projectSettings.section.danger.title"), icon: IconLucideAlertTriangle, danger: true },
]);

const contentRef = ref<HTMLElement | null>(null);
const headRef = ref<HTMLElement | null>(null);
const rootRef = ref<HTMLElement | null>(null);

// Templates auto-unwrap refs: the Ref itself cannot be passed to the content callback.
function setLayoutContent(el: HTMLElement | null) {
  contentRef.value = el;
}

const initialSection: SectionKey | null = (() => {
  const h = String(route.hash || "").replace("#", "");
  return (SECTION_KEYS as readonly string[]).includes(h) ? (h as SectionKey) : null;
})();
const { activeSection, scrollToSection } = useSectionScrollSpy(SECTION_KEYS, {
  queryScope: contentRef,
  header: headRef,
  root: rootRef,
  headerVar: "--ps-sticky-top",
  initial: initialSection ?? undefined,
});

// Run once only: later save refills must not jump again.
let deepLinkPending = initialSection != null;
watch(project, async scope => {
  if (!scope || !deepLinkPending || !initialSection) {
    return;
  }
  deepLinkPending = false;
  await nextTick();
  scrollToSection(initialSection);
});

// Replace only when the hash really changes: NavigationDuplicated is expected.
watch(activeSection, key => {
  const next = `#${key}`;
  if (route.hash !== next) {
    router.replace({ path: route.path, query: route.query, hash: next }).catch(() => {});
  }
});

function fieldMutation<TForm>(
  successMsg: string,
  submit: (form: TForm, id: number) => Promise<ProjectVO>,
  onApplied?: (data: ProjectVO) => void,
) {
  return useMutation<TForm, ProjectVO>(
    async form => {
      const brief = project.brief;
      if (brief == null) {
        throw missingContextError("project settings: project brief not loaded");
      }
      return submit(form, brief.id);
    },
    {
      fieldSink: settingsForm.validation.fieldSink,
      onSuccess: data => {
        projectStore.brief = data;
        onApplied?.(data);
        message({ kind: "success", message: successMsg });
      },
    },
  );
}

const basicMutation = fieldMutation<ProjectUpdateForm>(
  t("feat.projectSettings.feedback.savedBasic.title"),
  (form, id) => ProjectsApi.update({ id, body: form }),
  syncFromBrief,
);
const visibilityMutation = fieldMutation<ProjectVisibilityForm>(
  t("feat.projectSettings.feedback.savedVisibility.title"),
  (form, id) => ProjectsApi.updateVisibility({ id, body: form }),
  data => {
    // The response is authoritative: never keep the optimistic local value when the field is omitted.
    const serverValue = data.visibility ?? projectFormsFromBrief(data).visibility.visibility;
    confirmedVisibility.value = serverValue;
    appliedVisibility.value = serverValue;
    visibilityValue.value = serverValue;
  },
);
const archiveMutation = useMutation<ProjectVO, ProjectVO>(
  async b => {
    if (b.archived) {
      await ProjectsApi.unarchive({ id: b.id });
    } else {
      await ProjectsApi.archive({ id: b.id });
    }
    return await ProjectsApi.get({ id: b.id });
  },
  {
    onSuccess: fresh => {
      projectStore.brief = fresh;
      message({
        kind: "success",
        message: fresh.archived
          ? t("entity.project.feedback.unarchived.title")
          : t("entity.project.feedback.archived.title"),
      });
    },
  },
);
const briefRefreshMutation = useMutation<number, ProjectVO>(id => ProjectsApi.get({ id }));

type LifecycleMode = "archive" | "delete";
const lifecycleMode = ref<LifecycleMode>("archive");
const showLifecycle = ref(false);

function openLifecycle(mode: LifecycleMode): void {
  lifecycleMode.value = mode;
  showLifecycle.value = true;
}

async function handleUnarchive(): Promise<void> {
  const target = project.brief;
  if (!target?.archived) {
    return;
  }
  if (!(await confirmArchive(target))) {
    return;
  }
  await archiveMutation.run(target);
}

async function handleArchiveEntry(): Promise<void> {
  if (project.brief?.archived) {
    await handleUnarchive();
    return;
  }
  openLifecycle("archive");
}

async function onLifecycleCompleted(mode: LifecycleMode): Promise<void> {
  if (mode === "delete") {
    await router.push({ name: "landing" }).catch(() => {});
    return;
  }
  const target = project.brief;
  if (!target) {
    return;
  }
  const result = await briefRefreshMutation.run(target.id);
  if (result.ok) {
    projectStore.brief = result.data;
  }
}

const pathForm = useFormModel({
  defaultValues: (): ProjectPathForm => ({ path: "" }),
  schema: {
    path: pathRules,
  },
});
// LcFormScope needs the FormModel itself: pass it as a plain property to avoid ref unwrapping.
const pathFormScope = { form: pathForm };
const showPathModal = ref(false);
const pathError = ref<AppError | null>(null);
const pathMutation = useMutation<ProjectPathForm, ProjectVO>(
  async form => {
    const brief = project.brief;
    if (brief == null) {
      throw missingContextError("project settings: project brief not loaded");
    }
    return ProjectsApi.updatePath({ id: brief.id, body: form });
  },
  {
    fieldSink: pathForm.validation.fieldSink,
    errorsToCaller: true,
    onSuccess: data => {
      projectStore.brief = data;
      showPathModal.value = false;
      message({ kind: "success", message: t("feat.projectSettings.feedback.savedPath.title") });
      // The old path is released: move the current URL (hash included) to the new fullPath.
      const next = data.fullPath;
      if (next && next !== String(route.params[PROJECT_FULL_PATH_PARAM] ?? "")) {
        void router.replace({ path: projectSectionPath(next, "settings"), hash: route.hash }).catch(() => {});
      }
    },
  },
);

function openPathModal() {
  pathForm.reset({ path: project.brief?.path ?? "" });
  pathError.value = null;
  pathMutation.reset();
  showPathModal.value = true;
}

async function confirmPathChange(): Promise<boolean> {
  if (!project.brief) {
    return false;
  }
  if (!pathForm.validation.validate()) {
    return false;
  }
  const result = await pathMutation.run({ path: pathForm.value.path });
  const err = result.ok ? undefined : result.error;
  // Validation errors already reach the field via fieldSink: show only the others.
  pathError.value = err && err.domain !== "validation" ? err : null;
  // Must report this call's verdict: `undefined` reads as success and would close the modal on a failed rename.
  return result.ok;
}

async function handleSaveBasic(): Promise<boolean> {
  if (!settingsForm.validation.validate()) {
    return false;
  }
  const { name, description } = settingsForm.value;
  const result = await basicMutation.run({ name, description });
  return result.ok;
}

function handleSaveVisibility(value: ProjectVisibilityForm["visibility"]) {
  return visibilityMutation.run({ visibility: value });
}

function visibilityLabelOf(v: ProjectVisibilityForm["visibility"]): string {
  return ENUMS.visibility[v]?.label() ?? v;
}

function onVisibilityPick(next: unknown) {
  const value = next as ProjectVisibilityForm["visibility"];
  if (typeof value !== "string" || value === appliedVisibility.value) {
    return;
  }
  pendingVisibility.value = value;
  visibilityConfirmShow.value = true;
}

let visibilitySeq = 0;

function onVisibilityConfirm() {
  const seq = ++visibilitySeq;
  const next = pendingVisibility.value;
  appliedVisibility.value = next;
  visibilityValue.value = next;
  visibilityConfirmShow.value = false;
  void handleSaveVisibility(next).then(result => {
    if (seq !== visibilitySeq || result.ok) {
      return;
    }
    appliedVisibility.value = confirmedVisibility.value;
    visibilityValue.value = confirmedVisibility.value;
  });
}

function onVisibilityCancel() {
  visibilityValue.value = appliedVisibility.value;
  visibilityConfirmShow.value = false;
}

const showAvatarDialog = ref(false);

function onAvatarApplied(version: number) {
  const b = projectStore.brief;
  if (b) {
    projectStore.brief = { ...b, avatarRevision: version };
  }
}

function onAvatarRemoved() {
  const b = projectStore.brief;
  if (b) {
    projectStore.brief = { ...b, avatarRevision: 0 };
  }
}

async function openAvatarDialog() {
  showAvatarDialog.value = true;
}
</script>

<template>
  <section v-if="project" ref="rootRef" class="libci-page libci-page--flow libci-settings libci-generic-settings">
    <div ref="headRef" class="ps-head">
      <PageHeader :desc="t('feat.projectSettings.desc')" :title="t('feat.projectSettings.page.title')" />

      <div v-if="project.brief?.archived" class="ps-banner" role="status">
        {{ t("entity.projectSettings.status.archived.banner") }}
      </div>
    </div>

    <LcSectionLayout
      :active="activeSection"
      :items="sections"
      :nav-label="t('feat.projectSettings.navAria')"
      :set-content-el="setLayoutContent"
      nav-top="var(--ps-sticky-top, 90px)"
      tail-min-height="calc((100vh - var(--ps-sticky-top, 0px) - 40px) / 2)"
      @select="scrollToSection"
    >
      <section :class="{ 'is-active': activeSection === 'general' }" class="libci-form-section" data-section="general">
        <header class="libci-panel__section-title">
          <h3 class="libci-form-section__title">
            {{ t("feat.projectSettings.section.general.title") }}
          </h3>
          <p class="libci-form-section__title--sub">
            {{ t("feat.projectSettings.section.general.desc") }}
          </p>
        </header>
        <div class="ps-section__body">
          <NForm
            class="libci-form--label-left"
            label-align="left"
            label-placement="left"
            label-width="var(--form-label-width)"
          >
            <LcFormItem path="name">
              <template #label>
                <div class="libci-form-field-label">
                  <span>{{ t("base.props.name") }}</span>
                  <small>{{ t("entity.project.props.name.hint") }}</small>
                </div>
              </template>
              <NInput
                v-model:value="settingsForm.name"
                :disabled="manageDisabled"
                :placeholder="t('entity.project.props.name.placeholder')"
              />
            </LcFormItem>
            <LcFormItem path="description">
              <template #label>
                <div class="libci-form-field-label">
                  <span>{{ t("base.props.description") }}</span>
                  <small>{{ t("entity.project.props.description.hint") }}</small>
                </div>
              </template>
              <NInput
                v-model:value="settingsForm.description"
                :autosize="{ minRows: 2, maxRows: 4 }"
                :disabled="manageDisabled"
                type="textarea"
              />
            </LcFormItem>
          </NForm>
        </div>
        <footer class="libci-form__actions">
          <ActionButton
            :access-decision="() => saveDecision"
            :action="handleSaveBasic"
            :icon="IconLucideSave"
            size="medium"
            tone="brand"
          >
            {{ t("base.action.save.label") }}
          </ActionButton>
        </footer>
      </section>

      <section :class="{ 'is-active': activeSection === 'avatar' }" class="libci-form-section" data-section="avatar">
        <header class="libci-panel__section-title">
          <h3 class="libci-form-section__title">
            {{ t("feat.projectSettings.section.avatar") }}
          </h3>
        </header>
        <div class="ps-section__body">
          <NForm
            class="libci-form--label-left"
            label-align="left"
            label-placement="left"
            label-width="var(--form-label-width)"
          >
            <LcFormItem display>
              <template #label>
                <div class="libci-form-field-label">
                  <small>{{ t("entity.project.props.avatar.desc") }}</small>
                </div>
              </template>
              <div class="libci-avatar-edit">
                <AvatarView
                  :id="project.brief?.id ?? 0"
                  :name="project.brief?.name ?? project.brief?.fullPath"
                  :size="96"
                  :version="project.brief?.avatarRevision"
                  kind="project"
                />
                <ActionButton
                  :access-decision="() => writeDecision"
                  :icon="IconLucidePencil"
                  :on-click="openAvatarDialog"
                  :tooltip="t('entity.project.action.editAvatar.label')"
                  class="libci-avatar-edit__btn"
                  tone="brand"
                />
              </div>
            </LcFormItem>
          </NForm>
        </div>
      </section>

      <AvatarEditDrawer
        :id="project.brief?.id ?? 0"
        v-model:show="showAvatarDialog"
        :name="project.brief?.name ?? project.brief?.fullPath"
        :version="project.brief?.avatarRevision"
        kind="project"
        @applied="onAvatarApplied"
        @removed="onAvatarRemoved"
      />

      <section
        :class="{ 'is-active': activeSection === 'danger' }"
        class="libci-form-section libci-form-section--danger"
        data-section="danger"
      >
        <header class="libci-panel__section-title">
          <h3 class="libci-form-section__title">
            {{ t("feat.projectSettings.section.danger.title") }}
          </h3>
          <p class="libci-form-section__title--sub">
            {{ t("feat.projectSettings.section.danger.desc") }}
          </p>
        </header>
        <div class="ps-section__body">
          <NForm
            class="libci-form--label-left"
            label-align="left"
            label-placement="left"
            label-width="var(--form-label-width)"
          >
            <LcFormItem>
              <template #label>
                <div class="libci-form-field-label">
                  <span>{{ t("base.props.visibility") }}</span>
                  <small>{{ t("entity.project.props.visibility.desc") }}</small>
                </div>
              </template>
              <div class="libci-actions libci-actions--fixed">
                <PopConfirm
                  v-model:show="visibilityConfirmShow"
                  :action="async () => onVisibilityConfirm()"
                  :negative="onVisibilityCancel"
                  :title="
                    t('entity.project.action.setVisibility.confirm', { value: visibilityLabelOf(pendingVisibility) })
                  "
                  manual
                  type="primary"
                >
                  <template #trigger>
                    <EnumSelect
                      :clearable="false"
                      :disabled="manageDisabled || archived"
                      :filterable="false"
                      :model-value="visibilityValue"
                      :options="ENUMS.visibility"
                      style="width: var(--control-md)"
                      @update:model-value="onVisibilityPick"
                    />
                  </template>
                </PopConfirm>
              </div>
            </LcFormItem>
            <LcFormItem>
              <template #label>
                <div class="libci-form-field-label">
                  <span>{{ t("feat.projectSettings.section.archive") }}</span>
                  <small>{{
                    t("entity.projectSettings.status.current.label", {
                      state: project.brief?.archived
                        ? t("entity.projectSettings.status.archived.label")
                        : t("entity.projectSettings.status.normal.label"),
                    })
                  }}</small>
                </div>
              </template>
              <div class="libci-actions libci-actions--fixed">
                <ActionButton
                  :access-decision="() => canManageSettings"
                  :action="handleArchiveEntry"
                  :icon="project.brief?.archived ? IconLucideArchiveRestore : IconLucideArchive"
                  size="medium"
                  tone="warning"
                >
                  {{
                    project.brief?.archived
                      ? t("entity.project.action.unarchive.label")
                      : t("entity.project.action.archive.label")
                  }}
                </ActionButton>
              </div>
            </LcFormItem>
            <LcFormItem>
              <template #label>
                <div class="libci-form-field-label">
                  <span>{{ t("entity.project.props.path.label") }}</span>
                  <small>{{ t("entity.project.props.path.hint") }}</small>
                </div>
              </template>
              <div class="libci-actions libci-actions--fixed">
                <ActionButton
                  :access-decision="() => writeDecision"
                  :icon="IconLucideLink"
                  size="medium"
                  tone="warning"
                  @click="openPathModal"
                >
                  {{ t("entity.project.action.setPath.label") }}
                </ActionButton>
              </div>
            </LcFormItem>
            <LcFormItem>
              <template #label>
                <div class="libci-form-field-label">
                  <span>{{ t("entity.project.action.delete.label") }}</span>
                  <small>{{ t("feat.projectSettings.action.delete.tooltip") }}</small>
                </div>
              </template>
              <div class="libci-actions libci-actions--fixed">
                <ActionButton
                  :access-decision="() => deleteDecision"
                  :icon="IconLucideTrash2"
                  tone="danger"
                  @click="openLifecycle('delete')"
                >
                  {{ t("base.action.delete.label") }}
                </ActionButton>
              </div>
            </LcFormItem>
          </NForm>
        </div>
      </section>
    </LcSectionLayout>

    <ProjectLifecycleDrawer
      v-model:show="showLifecycle"
      :mode="lifecycleMode"
      :project="project.brief"
      @completed="onLifecycleCompleted"
    />

    <LcStrictConfirmModal
      v-model:show="showPathModal"
      :action="confirmPathChange"
      :confirm-label="t('entity.project.action.setPath.confirm.label')"
      :confirm-tooltip="t('entity.project.action.setPath.confirm.tooltip')"
      :error="pathError"
      :expected="project.brief?.path ?? ''"
      :field-hint="t('entity.project.action.setPath.confirm.path.hint')"
      :field-label="t('base.props.path')"
      :icon="IconLucideLink"
      :message="t('entity.project.action.setPath.confirm.message', { fullPath: project.brief?.fullPath })"
      :mismatch-message="t('feat.projectSettings.feedback.pathMismatch.title')"
      :title="t('entity.project.action.setPath.confirm.title')"
    >
      <NForm label-placement="top">
        <LcFormScope :form="pathFormScope.form">
          <LcFormItem :label="t('entity.project.props.path.label')" path="path">
            <NInput v-model:value="pathForm.path" :placeholder="t('entity.project.props.path.placeholder')" />
          </LcFormItem>
        </LcFormScope>
      </NForm>
    </LcStrictConfirmModal>
  </section>
</template>

<style scoped>
.ps-banner {
  padding: var(--space-sm) var(--space-sm);
  border: 1px solid var(--libci-color-warning);
  border-radius: var(--radius-md);
  background: var(--libci-color-warning-bg);
  color: var(--libci-color-text-primary);
}

.ps-head {
  position: sticky;
  top: 0;
  z-index: 3;
  display: flow-root;
  padding-bottom: var(--space-md);
  background: var(--n-color);
}

.ps-section__body {
  display: grid;
  gap: var(--space-md);
}

.libci-avatar-edit {
  position: relative;
  display: inline-block;
}
</style>

<!-- Unscoped: the h()-rendered NButton behind ActionButton carries no data-v, so it must be global. -->
<style>
.libci-avatar-edit__btn {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
  border-radius: var(--radius-md);
  display: flex;
  align-items: center;
  justify-content: center;
  color: var(--libci-color-on-fill);
  background: var(--libci-color-avatar-scrim);
  text-shadow: 0 1px 3px var(--libci-color-avatar-scrim-shadow);
  transition: background var(--transition-fast) ease;
}

.libci-avatar-edit:hover .libci-avatar-edit__btn,
.libci-avatar-edit:focus-within .libci-avatar-edit__btn {
  background: var(--libci-color-avatar-scrim-hover);
}
</style>
