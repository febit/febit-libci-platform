<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import { missingContextError } from "@/shared/http/error";
import type { ProjectSpaceMoveForm, ProjectSpaceVO } from "@/api/schema";
import { NForm } from "naive-ui";
import { computed, provide, ref } from "vue";
import { useI18n } from "vue-i18n";
import IconLucideSave from "~icons/lucide/save";
import { AdminProjectSpacesApi } from "@/api";
import { LC_FORM_MODEL_KEY, useFormModel } from "@/shared/form/useFormModel";
import { useFeedback } from "@/shared/composables/useFeedback";
import { useFormAction } from "@/shared/form/useFormAction";
import SpaceTreeSelect from "@/components/business/SpaceTreeSelect.vue";

defineOptions({ name: "AdminSpaceMoveDrawer" });

const props = defineProps<{ space: ProjectSpaceVO | null }>();
const emit = defineEmits<{ (e: "saved"): void }>();
const show = defineModel<boolean>("show", { required: true });
const { message } = useFeedback();
const { t } = useI18n();

const id = ref<number | null>(null);

function emptyForm(): { parentId: number | null } {
  return { parentId: null };
}

const form = useFormModel<{ parentId: number | null }>({
  defaultValues: emptyForm,
  draft: {
    featureKey: "admin-space-move",
    id: () => `${props.space?.id ?? "new"}`,
  },
});
provide(LC_FORM_MODEL_KEY, form);

const action = useFormAction(form, {
  submit: (f: { parentId: number | null }) => {
    if (id.value == null) {
      throw missingContextError("space move drawer: missing space id");
    }
    const body: ProjectSpaceMoveForm = { parentId: f.parentId ?? undefined };
    return AdminProjectSpacesApi.move({ id: id.value, body });
  },
  onSuccess: () => {
    show.value = false;
    emit("saved");
    message({ kind: "success", message: t("feat.space.move.feedback.moved.title") });
  },
});

const submitError = action.error;

const targetSpace = ref<ProjectSpaceVO | null>(null);

function onTargetSelect(node: ProjectSpaceVO | null): void {
  targetSpace.value = node;
}

const footerHint = computed(() => {
  if (form.value.parentId == null || !targetSpace.value || !props.space) {
    return undefined;
  }
  return t("feat.space.move.hintTo", {
    space: props.space.fullPath || props.space.name,
    target: targetSpace.value.fullPath || targetSpace.value.name,
  });
});

function nodeDisabled(node: ProjectSpaceVO): boolean {
  return props.space != null && node.id === props.space.id;
}

function load(): void {
  const row = props.space;
  if (!row) {
    return;
  }
  id.value = row.id;
  targetSpace.value = null;
  action.reset(emptyForm());
}

const hosts = { form };
</script>

<template>
  <LcFormDrawer
    v-model:show="show"
    :error="submitError"
    :form="hosts.form"
    :hint="footerHint"
    :load="load"
    :title="t('feat.space.move.title')"
    :width="480"
  >
    <NForm class="libci-form-sections" label-placement="top" @submit.prevent="action.submit">
      <section class="libci-form-section">
        <LcFormItem :label="t('feat.space.move.current')" display>
          <span>{{ props.space?.fullPath || props.space?.name || "—" }}</span>
        </LcFormItem>
        <LcFormItem :label="t('feat.space.move.targetParent')">
          <SpaceTreeSelect
            v-model="form.parentId"
            :node-disabled="nodeDisabled"
            :placeholder="t('feat.home.createWizard.filters.targetSpace.placeholder.admin')"
            clearable
            mode="admin"
            @select="onTargetSelect"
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
