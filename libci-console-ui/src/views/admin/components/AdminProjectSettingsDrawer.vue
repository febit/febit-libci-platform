<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import { projectNotLoadedError } from "@/shared/http/error";
import type {
  ProjectBasicVO,
  ProjectPathVO,
  ProjectUpdateForm,
  ProjectVisibilityForm,
  ProjectVisibilityVO,
  ProjectVO,
} from "@/api/schema";
import { NForm, NInput, NTabPane, NTabs } from "naive-ui";
import { useI18n } from "vue-i18n";
import IconLucideEye from "~icons/lucide/eye";
import IconLucideFolderTree from "~icons/lucide/folder-tree";
import IconLucideImage from "~icons/lucide/image";
import IconLucideSave from "~icons/lucide/save";
import { AdminProjectsApi } from "@/api";
import { useFeedback } from "@/shared/composables/useFeedback";
import { emptyText, useFormModel } from "@/shared/form/useFormModel";
import { useMutation } from "@/shared/composables/useMutation";
import { dirtySaveDecision } from "@/domain/permission";
import { ENUMS } from "@/components/meta/enums";
import { pathRules, projectBasicSchema } from "@/validation";

defineOptions({ name: "AdminProjectSettingsDrawer" });

const props = defineProps<{ project: ProjectVO | null }>();
const emit = defineEmits<{ (e: "saved"): void }>();
const show = defineModel<boolean>("show", { required: true });
const { message } = useFeedback();
const { t } = useI18n();

const tab = ref<"basic" | "visibility">("basic");
const activeId = ref<number | null>(null);
const activeName = ref("");
const title = computed(() => t("feat.projectEdit.title", { name: activeName.value || "—" }));

function requireActiveId(): number {
  const id = activeId.value;
  if (id == null) {
    throw projectNotLoadedError();
  }
  return id;
}

const basicForm = useFormModel({
  defaultValues: () => ({ name: "", description: "" }),
  schema: projectBasicSchema,
  normalize: { description: emptyText },
  highlightChanged: true,
  draft: {
    featureKey: "admin-project",
    id: () => `${props.project?.id ?? "new"}:basic`,
  },
});
const visibilityForm = useFormModel({
  defaultValues: (): ProjectVisibilityForm => ({ visibility: "PRIVATE" }),
  highlightChanged: true,
  draft: {
    featureKey: "admin-project",
    id: () => `${props.project?.id ?? "new"}:visibility`,
  },
});
const pathForm = useFormModel({
  defaultValues: () => ({ path: "" }),
  schema: {
    path: pathRules,
  },
  highlightChanged: true,
  draft: {
    featureKey: "admin-project",
    id: () => `${props.project?.id ?? "new"}:path`,
  },
});
const basicSaveDecision = computed(() => dirtySaveDecision(true, basicForm.dirty, t("base.action.save.tooltip")));
const visibilitySaveDecision = computed(() =>
  dirtySaveDecision(true, visibilityForm.dirty, t("base.action.save.tooltip")),
);
const pathSaveDecision = computed(() => dirtySaveDecision(true, pathForm.dirty, t("base.action.save.tooltip")));

const scopeHosts = { basic: basicForm, visibility: visibilityForm, path: pathForm };

const basicMutation = useMutation<ProjectUpdateForm, ProjectBasicVO>(
  form => AdminProjectsApi.update({ id: requireActiveId(), body: form }),
  {
    fieldSink: basicForm.validation.fieldSink,
    onSuccess: data => {
      basicForm.draft?.commit();
      // Reset is load: values and baseline must update together.
      basicForm.reset({ name: data.name ?? "", description: data.description ?? "" });
      emit("saved");
      message({ kind: "success", message: t("feat.projectEdit.feedback.updated.title") });
    },
  },
);

const visibilityMutation = useMutation<ProjectVisibilityForm, ProjectVisibilityVO>(
  form => AdminProjectsApi.updateVisibility({ id: requireActiveId(), body: form }),
  {
    fieldSink: visibilityForm.validation.fieldSink,
    onSuccess: data => {
      visibilityForm.draft?.commit();
      if (data.visibility !== undefined) {
        visibilityForm.reset({ visibility: data.visibility });
      }
      emit("saved");
      message({ kind: "success", message: t("feat.projectEdit.feedback.visibilityUpdated.title") });
    },
  },
);

const pathMutation = useMutation<{ path: string }, ProjectPathVO>(
  form => AdminProjectsApi.updatePath({ id: requireActiveId(), body: form }),
  {
    fieldSink: pathForm.validation.fieldSink,
    onSuccess: data => {
      pathForm.draft?.commit();
      pathForm.reset({ path: data.path ?? pathForm.value.path });
      emit("saved");
      message({ kind: "success", message: t("feat.projectEdit.feedback.pathUpdated.title") });
    },
  },
);

async function saveVisibility(): Promise<boolean> {
  const result = await visibilityMutation.run({ visibility: visibilityForm.value.visibility });
  return result.ok;
}

watch(show, v => {
  if (!v) {
    return;
  }
  const row = props.project;
  if (!row) {
    return;
  }
  activeId.value = row.id;
  activeName.value = row.name ?? row.fullPath;
  // Reset is load: it clears validation and retriggers each draft's detect, so no errors show on open.
  basicForm.reset({ name: row.name ?? "", description: row.description ?? "" });
  visibilityForm.reset({ visibility: row.visibility ?? "PRIVATE" });
  pathForm.reset({ path: row.path ?? "" });
  tab.value = "basic";
  basicMutation.reset();
  visibilityMutation.reset();
  pathMutation.reset();
});

const showAvatarDialog = ref(false);

function onAvatarApplied() {
  emit("saved");
}

function onAvatarRemoved() {
  emit("saved");
}

function openAvatarDialog(): void {
  showAvatarDialog.value = true;
}

async function handleSaveBasic(): Promise<boolean> {
  if (!basicForm.validation.validate()) {
    return false;
  }
  const result = await basicMutation.run({ name: basicForm.value.name, description: basicForm.value.description });
  return result.ok;
}

async function handleSavePath(): Promise<boolean> {
  if (!pathForm.validation.validate()) {
    return false;
  }
  const result = await pathMutation.run({ path: pathForm.value.path });
  return result.ok;
}
</script>

<template>
  <LcFormDrawer v-model:show="show" :title="title" :width="560">
    <NTabs v-model:value="tab" type="line">
      <NTabPane :tab="t('feat.projectEdit.tab.basic')" name="basic">
        <LcFormDraftRestoreBar :api="scopeHosts.basic.draft" />
        <NForm class="libci-form-sections" label-placement="top" @submit.prevent="handleSaveBasic">
          <LcFormScope :form="scopeHosts.basic">
            <section class="libci-form-section">
              <LcFormItem :label="t('base.props.name')" path="name">
                <NInput v-model:value="basicForm.name" :placeholder="t('entity.project.props.name.placeholder')" />
              </LcFormItem>
              <LcFormItem :label="t('base.props.description')" path="description">
                <NInput
                  v-model:value="basicForm.description"
                  :autosize="{ minRows: 2, maxRows: 4 }"
                  :placeholder="t('entity.project.props.description.placeholder')"
                  type="textarea"
                />
              </LcFormItem>
            </section>
          </LcFormScope>
        </NForm>
      </NTabPane>
      <NTabPane :tab="t('feat.projectEdit.tab.visibility')" name="visibility">
        <LcFormDraftRestoreBar :api="scopeHosts.visibility.draft" />
        <LcFormDraftRestoreBar :api="scopeHosts.path.draft" />
        <div class="libci-form-sections">
          <NForm label-placement="top" @submit.prevent="saveVisibility">
            <LcFormScope :form="scopeHosts.visibility">
              <section class="libci-form-section">
                <LcFormItem :label="t('base.props.visibility')" path="visibility">
                  <EnumRadio v-model="visibilityForm.visibility" :options="ENUMS.visibility" name="projVisibility" />
                </LcFormItem>
              </section>
            </LcFormScope>
          </NForm>
          <NForm label-placement="top" @submit.prevent="handleSavePath">
            <LcFormScope :form="scopeHosts.path">
              <section class="libci-form-section">
                <LcFormItem :label="t('entity.project.props.path.label')" path="path">
                  <NInput v-model:value="pathForm.path" :placeholder="t('entity.project.props.path.placeholder')" />
                </LcFormItem>
              </section>
            </LcFormScope>
          </NForm>
          <section class="libci-form-section">
            <LcFormItem :label="t('cmp.avatar.title')">
              <div class="libci-row libci-actions libci-actions--fixed">
                <AvatarView
                  :id="props.project?.id ?? 0"
                  :name="props.project?.name ?? props.project?.fullPath"
                  :size="72"
                  :version="props.project?.avatarRevision"
                  kind="project"
                />
                <ActionButton :icon="IconLucideImage" size="medium" tone="indigo" @click="openAvatarDialog">
                  {{ t("cmp.avatar.action.change.label") }}
                </ActionButton>
              </div>
            </LcFormItem>
          </section>
        </div>
      </NTabPane>
    </NTabs>
    <template #footer>
      <div class="libci-row libci-actions libci-actions--fixed">
        <ActionButton
          v-if="tab === 'basic'"
          :access-decision="() => basicSaveDecision"
          :action="handleSaveBasic"
          :icon="IconLucideSave"
          size="medium"
          tone="brand"
        >
          {{ t("base.action.save.label") }}
        </ActionButton>
        <template v-else>
          <ActionButton
            :access-decision="() => visibilitySaveDecision"
            :action="saveVisibility"
            :icon="IconLucideEye"
            size="medium"
            tone="brand"
          >
            {{ t("feat.projectEdit.action.saveVisibility.label") }}
          </ActionButton>
          <ActionButton
            :access-decision="() => pathSaveDecision"
            :action="handleSavePath"
            :icon="IconLucideFolderTree"
            size="medium"
            type="tertiary"
          >
            {{ t("feat.projectEdit.action.savePath.label") }}
          </ActionButton>
        </template>
      </div>
    </template>
  </LcFormDrawer>

  <AvatarEditDrawer
    :id="props.project?.id ?? 0"
    v-model:show="showAvatarDialog"
    :name="props.project?.name ?? props.project?.fullPath"
    :version="props.project?.avatarRevision"
    kind="project"
    @applied="onAvatarApplied"
    @removed="onAvatarRemoved"
  />
</template>
