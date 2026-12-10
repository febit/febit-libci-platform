<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { ProjectCreateForm, ProjectSpaceVO } from "@/api/schema";
import type { CreateWizardMode } from "@/composables";
import { useCreateWizard } from "@/composables";

import { NForm, NInput, NRadioButton, NRadioGroup } from "naive-ui";

import { computed, provide, ref } from "vue";
import { useI18n } from "vue-i18n";
import { useRouter } from "vue-router";
import IconLucidePlus from "~icons/lucide/plus";
import { ProjectsApi } from "@/api";
import { LC_FORM_MODEL_KEY, useFormModel } from "@/shared/form/useFormModel";
import { useBus } from "@/shared/composables/useBus";
import { useFeedback } from "@/shared/composables/useFeedback";
import { useFormAction } from "@/shared/form/useFormAction";
import { ENUMS } from "@/components/meta/enums";
import { projectHomePath } from "@/router/projectRoutes";
import { projectSchema, slugify } from "@/validation";

const props = withDefaults(
  defineProps<{
    mode: CreateWizardMode;
  }>(),
  {},
);

const show = defineModel<boolean>("show", { required: true });
const wizard = useCreateWizard();
const { presetParentId } = wizard;
const bus = useBus();
const router = useRouter();
const { message } = useFeedback();
const { t } = useI18n();

const title = computed(() => t("feat.home.createWizard.title.project"));

const selectedId = ref<number | null>(null);

const selected = ref<ProjectSpaceVO | null>(null);

function onSelectSpace(node: ProjectSpaceVO | null): void {
  selected.value = node;
}

const selectedAccesses = computed<Set<string>>(
  () => new Set(selected.value?.membership?.accesses?.map(a => a.value).filter((v): v is string => v != null) ?? []),
);

function isNodeDisabled(node: ProjectSpaceVO): boolean {
  const accesses = new Set(node.membership?.accesses?.map(a => a.value).filter((v): v is string => v != null) ?? []);
  return !accesses.has("CREATE_PROJECT");
}

const parentNodeDisabled = computed(() => (props.mode === "user" ? isNodeDisabled : undefined));

const form = useFormModel({
  defaultValues: () => ({
    name: "",
    path: "",
    visibility: "INTERNAL" as "PRIVATE" | "INTERNAL" | "PUBLIC",
    description: "",
    ownerSelf: true,
    owners: [] as number[],
  }),
  schema: projectSchema,
  draft: {
    featureKey: "project-create",
    id: () => `${props.mode}:new`,
  },
});
provide(LC_FORM_MODEL_KEY, form);
const effectiveSlug = computed(() => form.value.path || slugify(form.value.name));

function resetForm() {
  form.reset();
}

function load() {
  selectedId.value = presetParentId.value ?? null;
  resetForm();
}

let submitSession = 0;
const action = useFormAction(form, {
  submit: async (f: ProjectCreateForm) => {
    submitSession = wizard.generation.value;
    return await ProjectsApi.create({ body: f });
  },
  errorsToCaller: false,
  build: d => ({
    spaceId: (selected.value as NonNullable<typeof selected.value>).id,
    name: d.name,
    path: effectiveSlug.value,
    visibility: d.visibility,
    description: d.description,
    ownerSelf: d.ownerSelf,
    owners: d.owners,
  }),
  extraValidate: d => {
    const manual: Record<string, string | undefined> = {};
    if (!effectiveSlug.value && d.name.trim()) {
      manual.path = t("feat.home.createWizard.feedback.invalidNamePath.desc");
    }
    if (!selected.value) {
      manual.parentId = t("feat.home.createWizard.action.selectTarget.label");
    } else if (props.mode === "user" && !selectedAccesses.value.has("CREATE_PROJECT")) {
      manual.parentId = t("feat.home.createWizard.feedback.noCreateProject.desc");
    }
    return manual;
  },
  onSuccess: project => {
    if (!wizard.isCurrent(submitSession, "project")) {
      return;
    }
    show.value = false;
    message({ kind: "success", message: t("feat.home.createWizard.feedback.createdProject.title") });
    bus.dataChange.emit("project");
    router.push(projectHomePath(project.fullPath));
  },
});

const canSubmit = computed(() => !!selected.value);
const submitDisabledTip = computed(() =>
  !selected.value ? t("feat.home.createWizard.action.selectTarget.label") : "",
);
const hosts = { form };
</script>

<template>
  <LcFormDrawer
    v-model:show="show"
    :form="hosts.form"
    :hint="submitDisabledTip"
    :load="load"
    :title="title"
    :width="520"
  >
    <NForm class="libci-form-sections" label-placement="top" @submit.prevent="action.submit">
      <LcFormItem :label="t('feat.home.createWizard.filters.targetSpace.label')" path="parentId" required>
        <SpaceTreeSelect
          v-model="selectedId"
          :mode="props.mode"
          :node-disabled="parentNodeDisabled"
          :placeholder="t('feat.home.createWizard.filters.targetSpace.placeholder.projectUser')"
          @select="onSelectSpace"
        />
      </LcFormItem>

      <section class="libci-form-section">
        <LcFormItem :label="t('base.props.name')" path="name">
          <NInput v-model:value="form.name" :placeholder="t('feat.home.createWizard.props.name.placeholder')" />
        </LcFormItem>
        <LcFormItem :label="t('feat.home.createWizard.props.path.label')" flex path="path">
          <NInput
            v-model:value="form.path"
            :placeholder="
              effectiveSlug
                ? t('feat.home.createWizard.props.path.autoGen.label', { slug: effectiveSlug })
                : t('feat.home.createWizard.props.path.placeholder')
            "
          />
        </LcFormItem>
        <LcFormItem :label="t('base.props.visibility')">
          <EnumRadio v-model="form.visibility" :options="ENUMS.visibility" />
        </LcFormItem>
        <LcFormItem :label="t('base.props.description')" path="description">
          <NInput
            v-model:value="form.description"
            :autosize="{ minRows: 2, maxRows: 4 }"
            :placeholder="t('feat.home.createWizard.props.description.placeholder')"
            type="textarea"
          />
        </LcFormItem>
      </section>
      <section class="libci-form-section">
        <h3 class="libci-form-section__title">
          {{ t("feat.home.createWizard.owner.divider.project") }}
        </h3>
        <LcFormItem :label="t('feat.home.createWizard.action.addMeOwner.label')">
          <NRadioGroup v-model:value="form.ownerSelf">
            <NRadioButton :value="true">
              {{ t("base.props.yes") }}
            </NRadioButton>
            <NRadioButton :value="false">
              {{ t("base.props.no") }}
            </NRadioButton>
          </NRadioGroup>
        </LcFormItem>
        <LcFormItem :label="t('feat.home.createWizard.action.addOwners.label')" path="owners">
          <UserSelect
            v-model="form.owners"
            :mode="props.mode"
            :placeholder="t('feat.home.createWizard.filters.owners.placeholder')"
            multiple
          />
        </LcFormItem>
      </section>
    </NForm>
    <template #footer>
      <ActionButton :action="action.submit" :disabled="!canSubmit" :icon="IconLucidePlus" size="medium" tone="brand">
        {{ t("base.action.create.label") }}
      </ActionButton>
    </template>
  </LcFormDrawer>
</template>
