<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { ProjectSpaceCreateForm, ProjectSpaceVO } from "@/api/schema";
import type { CreateWizardMode } from "@/composables";
import { useCreateWizard } from "@/composables";

import { NForm, NInput, NRadioButton, NRadioGroup } from "naive-ui";
import { computed, provide, ref } from "vue";

import { useI18n } from "vue-i18n";
import IconLucidePlus from "~icons/lucide/plus";
import { ProjectSpacesApi } from "@/api";
import { LC_FORM_MODEL_KEY, useFormModel } from "@/shared/form/useFormModel";
import { useFeedback } from "@/shared/composables/useFeedback";
import { useFormAction } from "@/shared/form/useFormAction";
import { ENUMS } from "@/components/meta/enums";
import { MAX_DESC_LENGTH, MAX_NAME_LENGTH, maxLength, pathRules, requiredText, slugify } from "@/validation";

const props = withDefaults(
  defineProps<{
    mode: CreateWizardMode;
    /** Parent space to create under: locked when `lockable`, otherwise ignored. */
    parentId?: number | null;
    lockable?: boolean;
  }>(),
  { parentId: null, lockable: false },
);

const emit = defineEmits<{ (e: "created"): void }>();

const wizard = useCreateWizard();
const { presetParentId } = wizard;
const { message } = useFeedback();
const { t } = useI18n();

const title = computed(() => t("feat.home.createWizard.title.space"));

const parentRequiredAccess = computed<"CREATE_CHILD" | undefined>(() =>
  props.mode === "user" ? "CREATE_CHILD" : undefined,
);

const selectedId = ref<number | null>(null);

const lockedParentId = computed<number | null>(() => (props.lockable ? (props.parentId ?? null) : null));

const selected = ref<ProjectSpaceVO | null>(null);

function onSelectSpace(node: ProjectSpaceVO | null): void {
  selected.value = node;
}

const selectedHasAccess = computed<boolean>(() => {
  if (!parentRequiredAccess.value || !selected.value) {
    return true;
  }
  const accesses = selected.value.membership?.accesses?.map(a => a.value) ?? [];
  return accesses.includes(parentRequiredAccess.value);
});

const form = useFormModel({
  defaultValues: () => ({
    name: "",
    path: "",
    visibility: "INTERNAL" as "PRIVATE" | "INTERNAL" | "PUBLIC",
    description: "",
    ownerSelf: true,
    owners: [] as number[],
  }),
  schema: {
    name: [requiredText("base.props.name"), maxLength(MAX_NAME_LENGTH, "base.props.name")],
    path: pathRules,
    description: [maxLength(MAX_DESC_LENGTH, "base.props.description")],
  },
  draft: {
    featureKey: "space-create",
    id: () => `${props.mode}:new`,
  },
});
provide(LC_FORM_MODEL_KEY, form);
const effectiveSlug = computed(() => form.value.path || slugify(form.value.name));

function resetForm() {
  form.reset();
}

const show = defineModel<boolean>("show", { required: true });

function load() {
  selectedId.value = lockedParentId.value ?? presetParentId.value ?? null;
  resetForm();
}

let submitSession = 0;
const action = useFormAction(form, {
  submit: async (f: ProjectSpaceCreateForm) => {
    submitSession = wizard.generation.value;
    await ProjectSpacesApi.create({ body: f });
  },
  errorsToCaller: false,
  build: d => ({
    parentId: selected.value ? selected.value.id : undefined,
    name: d.name,
    path: effectiveSlug.value,
    visibility: d.visibility,
    description: d.description,
    ownerSelf: d.ownerSelf,
    owners: d.owners.length > 0 ? [...d.owners] : undefined,
  }),
  extraValidate: d => {
    const manual: Record<string, string | undefined> = {};
    if (!effectiveSlug.value && d.name.trim()) {
      manual.path = t("feat.home.createWizard.feedback.invalidNamePath.desc");
    }
    if (props.mode === "user") {
      if (!selected.value) {
        manual.parentId = t("feat.home.createWizard.action.selectTarget.label");
      } else if (!selectedHasAccess.value) {
        manual.parentId = t("feat.home.createWizard.feedback.noCreateChild.desc");
      }
    }
    return manual;
  },
  onSuccess: () => {
    if (!wizard.isCurrent(submitSession, "space")) {
      return;
    }
    show.value = false;
    emit("created");
    message({ kind: "success", message: t("feat.home.createWizard.feedback.createdSpace.title") });
  },
});

const canSubmit = computed(() => (props.mode === "admin" ? true : !!selected.value && selectedHasAccess.value));
const submitDisabledTip = computed(() => {
  if (props.mode === "admin") {
    return "";
  }
  if (!selected.value) {
    return t("feat.home.createWizard.action.selectTarget.label");
  }
  if (!selectedHasAccess.value) {
    return t("feat.home.createWizard.feedback.noCreateChild.desc");
  }
  return "";
});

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
      <LcFormItem
        :label="t('feat.home.createWizard.filters.targetSpace.label')"
        :required="props.mode === 'user'"
        path="parentId"
      >
        <SpaceTreeSelect
          v-model="selectedId"
          :disabled="lockedParentId != null"
          :mode="props.mode"
          :placeholder="
            props.mode === 'user'
              ? t('feat.home.createWizard.filters.targetSpace.placeholder.user')
              : t('feat.home.createWizard.filters.targetSpace.placeholder.admin')
          "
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
          {{ t("feat.home.createWizard.owner.divider.space") }}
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
