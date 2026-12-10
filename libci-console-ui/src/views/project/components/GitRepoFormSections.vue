<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { GitRepoBaseSlice } from "./quickLinkForm";
import type { GitRepoBrief } from "@/api/schema";
import { NForm, NInput, NInputNumber } from "naive-ui";
import { computed } from "vue";
import { useI18n } from "vue-i18n";
import { injectFormValue, NO_AUTOFILL_INPUT_PROPS } from "@/shared/form";
import GitRepoCloneUrlsSection from "./GitRepoCloneUrlsSection.vue";
import GitRepoCredentialSection from "./GitRepoCredentialSection.vue";

defineOptions({ name: "GitRepoFormSections" });

withDefaults(
  defineProps<{
    readonly?: boolean;
    mode: "create" | "edit";
    repo?: GitRepoBrief | null;
  }>(),
  { readonly: false, repo: null },
);

const { t } = useI18n();
const model = injectFormValue<GitRepoBaseSlice>();
const form = computed(() => model.value);
</script>

<template>
  <NForm :model="form" autocomplete="off" class="libci-form-sections" label-placement="top" @submit.prevent>
    <section class="libci-form-section">
      <LcFormItem :label="t('entity.gitRepo.props.instanceId.label')" path="instanceId">
        <GitInstanceSelect v-model="form.instanceId" :disabled="readonly" name="instanceId" />
      </LcFormItem>
      <LcFormItem :label="t('base.props.name')" path="name">
        <NInput
          v-model:value="form.name"
          :input-props="NO_AUTOFILL_INPUT_PROPS"
          :placeholder="t('entity.gitRepo.props.name.placeholder')"
        />
      </LcFormItem>
      <LcFormItem :label="t('base.props.path')" path="path">
        <NInput
          v-model:value="form.path"
          :disabled="readonly"
          :input-props="NO_AUTOFILL_INPUT_PROPS"
          :placeholder="t('entity.gitRepo.props.path.placeholder')"
        />
      </LcFormItem>
      <LcFormItem :label="t('base.props.description')" path="description">
        <NInput
          v-model:value="form.description"
          :autosize="{ minRows: 2, maxRows: 4 }"
          :input-props="NO_AUTOFILL_INPUT_PROPS"
          :placeholder="t('entity.gitRepo.props.description.placeholder')"
          type="textarea"
        />
      </LcFormItem>
    </section>
    <section class="libci-form-section">
      <h3 class="libci-form-section__title">
        {{ t("feat.projectGitRepos.section.cloneAddr") }}
      </h3>
      <GitRepoCloneUrlsSection :readonly="readonly" />
    </section>
    <section class="libci-form-section">
      <h3 class="libci-form-section__title">
        {{ t("feat.projectGitRepos.section.credential") }}
      </h3>
      <slot name="credential">
        <GitRepoCredentialSection :mode="mode" :repo="repo" />
      </slot>
    </section>
    <section class="libci-form-section">
      <h3 class="libci-form-section__title">
        {{ t("feat.projectGitRepos.section.link") }}
      </h3>
      <LcFormItem :label="t('entity.gitRepo.props.cmdbUid.label')" path="cmdbUid">
        <NInput v-model:value="form.cmdbUid" :input-props="NO_AUTOFILL_INPUT_PROPS" />
      </LcFormItem>
    </section>
    <section class="libci-form-section">
      <h3 class="libci-form-section__title">
        {{ t("feat.projectGitRepos.section.extra") }}
      </h3>
      <LcFormItem :label="t('entity.gitRepo.props.sourceAttrs.homeUrl.label')" path="sourceAttrs.homeUrl">
        <NInput v-model:value="form.sourceAttrs.homeUrl" :disabled="readonly" :input-props="NO_AUTOFILL_INPUT_PROPS" />
      </LcFormItem>
      <LcFormItem :label="t('entity.gitRepo.props.sourceAttrs.gitRepoId.label')" path="sourceAttrs.repoId">
        <NInputNumber
          v-model:value="form.sourceAttrs.repoId"
          :disabled="readonly"
          :keyboard="{ ArrowUp: false, ArrowDown: false }"
          :show-button="false"
          style="width: 100%"
        />
      </LcFormItem>
      <LcFormItem :label="t('entity.gitRepo.props.sourceAttrs.namespaceId.label')" path="sourceAttrs.namespaceId">
        <NInputNumber
          v-model:value="form.sourceAttrs.namespaceId"
          :disabled="readonly"
          :keyboard="{ ArrowUp: false, ArrowDown: false }"
          :show-button="false"
          style="width: 100%"
        />
      </LcFormItem>
      <LcFormItem :label="t('entity.gitRepo.props.sourceAttrs.namespacePath.label')" path="sourceAttrs.namespacePath">
        <NInput
          v-model:value="form.sourceAttrs.namespacePath"
          :disabled="readonly"
          :input-props="NO_AUTOFILL_INPUT_PROPS"
        />
      </LcFormItem>
      <LcFormItem
        :label="t('entity.gitRepo.props.sourceAttrs.rootNamespaceId.label')"
        path="sourceAttrs.rootNamespaceId"
      >
        <NInputNumber
          v-model:value="form.sourceAttrs.rootNamespaceId"
          :disabled="readonly"
          :keyboard="{ ArrowUp: false, ArrowDown: false }"
          :show-button="false"
          style="width: 100%"
        />
      </LcFormItem>
      <LcFormItem
        :label="t('entity.gitRepo.props.sourceAttrs.rootNamespacePath.label')"
        path="sourceAttrs.rootNamespacePath"
      >
        <NInput
          v-model:value="form.sourceAttrs.rootNamespacePath"
          :disabled="readonly"
          :input-props="NO_AUTOFILL_INPUT_PROPS"
        />
      </LcFormItem>
      <LcFormItem :label="t('entity.gitRepo.props.sourceAttrs.orgId.label')" path="sourceAttrs.orgId">
        <NInputNumber
          v-model:value="form.sourceAttrs.orgId"
          :disabled="readonly"
          :keyboard="{ ArrowUp: false, ArrowDown: false }"
          :show-button="false"
          style="width: 100%"
        />
      </LcFormItem>
      <LcFormItem :label="t('entity.gitRepo.props.sourceAttrs.orgPath.label')" path="sourceAttrs.orgPath">
        <NInput v-model:value="form.sourceAttrs.orgPath" :disabled="readonly" :input-props="NO_AUTOFILL_INPUT_PROPS" />
      </LcFormItem>
    </section>
  </NForm>
</template>
