<!--
 Copyright 2026-present febit.org (support@febit.org)
 SPDX-License-Identifier: Apache-2.0
-->
<script lang="ts" setup>
import type { IssuedCredentialAdminVO } from "@/api/schema";
import { computed, ref } from "vue";
import { useI18n } from "vue-i18n";
import { NButton, NDescriptionsItem, NInput, NModal } from "naive-ui";
import { AdminIssuedCredentialsApi } from "@/api";
import { ENUMS } from "@/components/meta/enums";
import GitRepoDisplay from "@/components/git/GitRepoDisplay.vue";
import ProjectDisplay from "@/components/project/ProjectDisplay.vue";
import RunnerDisplay from "@/components/runner/RunnerDisplay.vue";
import DescGroup from "@/components/ui/DescGroup.vue";
import { useMutation } from "@/shared/composables/useMutation";
import { formatExactTime } from "@/shared/utils/time";
import { credentialStatusOf, entityLabel, numericId } from "../issuedCredentialShared";

defineOptions({ name: "AdminIssuedCredentialLookupModal" });

const show = defineModel<boolean>("show", { required: true });
const { t } = useI18n();

const token = ref("");
const result = ref<IssuedCredentialAdminVO | null>(null);
const notFound = ref(false);
const scopeIdNumber = computed(() => numericId(result.value?.scopeId));

const lookup = useMutation<string, IssuedCredentialAdminVO | null>(value =>
  AdminIssuedCredentialsApi.findByToken({ body: { token: value } }),
);
const { loading } = lookup;

const status = computed(() => {
  const row = result.value;
  if (!row) {
    return "—";
  }
  const labels = {
    revoked: t("feat.issuedCredential.status.revoked"),
    expired: t("feat.issuedCredential.status.expired"),
    active: t("feat.issuedCredential.status.active"),
  };
  return labels[credentialStatusOf(row)];
});

async function submit() {
  if (loading.value) {
    return;
  }
  const value = token.value.trim();
  if (!value) {
    return;
  }
  result.value = null;
  notFound.value = false;
  const outcome = await lookup.run(value);
  if (!outcome.ok) {
    return;
  }
  if (outcome.data) {
    result.value = outcome.data;
  } else {
    notFound.value = true;
  }
}

function onOpen() {
  token.value = "";
  result.value = null;
  notFound.value = false;
  lookup.reset();
}
</script>

<template>
  <NModal
    v-model:show="show"
    :title="t('feat.issuedCredential.lookup.title')"
    preset="card"
    style="width: min(640px, 92vw)"
    @after-enter="onOpen"
  >
    <p class="libci-text-note">{{ t("feat.issuedCredential.lookup.hint") }}</p>
    <NInput
      v-model:value="token"
      :placeholder="t('feat.issuedCredential.lookup.props.token.placeholder')"
      show-password-on="click"
      type="password"
      @keyup.enter="submit"
    />
    <div class="libci-form__actions libci-form__actions--dialog">
      <NButton :loading="loading" type="primary" @click="submit">
        {{ t("feat.issuedCredential.lookup.action.search.label") }}
      </NButton>
    </div>

    <p v-if="notFound" class="libci-text-note">{{ t("feat.issuedCredential.lookup.notFound") }}</p>
    <DescGroup v-else-if="result" :columns="2">
      <NDescriptionsItem :label="t('feat.issuedCredential.props.name.label')">
        {{ result.name ?? "—" }}
      </NDescriptionsItem>
      <NDescriptionsItem :label="t('feat.issuedCredential.props.status.label')">
        {{ status }}
      </NDescriptionsItem>
      <NDescriptionsItem :label="t('feat.issuedCredential.props.subject.label')">
        <RunnerDisplay v-if="result.subjectType === 'RUNNER' && result.runner" :runner="result.runner" />
        <span v-else>{{ entityLabel(result.subjectType, result.subjectId, ENUMS.issuedCredentialSubjectType) }}</span>
      </NDescriptionsItem>
      <NDescriptionsItem :label="t('feat.issuedCredential.props.scope.label')">
        <ProjectDisplay
          v-if="result.scopeType === 'PROJECT' && (result.project || scopeIdNumber != null)"
          :fallback-id="scopeIdNumber"
          :project="result.project"
        />
        <GitRepoDisplay
          v-else-if="result.scopeType === 'GIT_REPO' && result.gitRepo"
          :link="false"
          :repo="result.gitRepo"
        />
        <span v-else>{{ entityLabel(result.scopeType, result.scopeId, ENUMS.issuedCredentialScope) }}</span>
      </NDescriptionsItem>
      <NDescriptionsItem :label="t('feat.issuedCredential.props.rotationGroup.label')">
        <CopyableText v-if="result.rotationGroup" :value="result.rotationGroup" mono />
        <span v-else>—</span>
      </NDescriptionsItem>
      <NDescriptionsItem :label="t('feat.issuedCredential.props.signingKeyId.label')">
        <CopyableText v-if="result.signingKeyId" :value="result.signingKeyId" mono />
        <span v-else>—</span>
      </NDescriptionsItem>
      <NDescriptionsItem :label="t('feat.issuedCredential.props.expiresAt.label')">
        {{ result.expiresAt ? formatExactTime(result.expiresAt) : "—" }}
      </NDescriptionsItem>
      <NDescriptionsItem :label="t('feat.issuedCredential.props.issued.label')">
        {{ result.createdAt ? formatExactTime(result.createdAt) : "—" }}
      </NDescriptionsItem>
    </DescGroup>
  </NModal>
</template>
